package com.smartdoc.api.integration.ai;

import com.smartdoc.api.integration.ai.exceptions.AiPermanentException;
import com.smartdoc.api.integration.ai.exceptions.AiTransientException;
import com.smartdoc.api.integration.ai.records.IngestCommand;
import com.smartdoc.api.integration.ai.records.IngestResult;
import com.smartdoc.api.integration.ai.services.HttpAiServiceClient;
import com.smartdoc.api.modules.document.enums.DocumentType;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs against a real local HTTP server, because timeouts and multipart encoding cannot be mocked faithfully.
 */
class HttpAiServiceClientTest {

    private final UUID id = UUID.randomUUID();
    private final IngestCommand command = new IngestCommand(
            id, DocumentType.PDF, "bài giảng.pdf", new ByteArrayResource("%PDF-content".getBytes()));
    private final ExecutorService serverThreads = Executors.newVirtualThreadPerTaskExecutor();
    private final CountDownLatch testIsOver = new CountDownLatch(1);

    private HttpServer server;
    private HttpAiServiceClient client;
    private volatile String receivedRequest;
    private volatile String receivedBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(serverThreads);
        server.start();
        client = new HttpAiServiceClient("http://localhost:" + server.getAddress().getPort(),
                Duration.ofMillis(500), Duration.ofMillis(500));
    }

    @AfterEach
    void stopServer() {
        testIsOver.countDown();
        server.stop(0);
        serverThreads.close();
    }

    @Test
    @DisplayName("ingest sends the file with its fields and returns the chunk count")
    void ingest_whenServiceSucceeds_returnsResult() {
        respond(200, """
                {"documentId": "%s", "chunkCount": 24}""".formatted(id));

        assertThat(client.ingest(command)).isEqualTo(new IngestResult(id, 24));

        assertThat(receivedRequest).isEqualTo("POST /ingest");
        assertThat(receivedBody).contains(
                "name=\"file\"", "%PDF-content",
                "name=\"documentId\"", id.toString(),
                "name=\"docType\"", "PDF",
                "name=\"fileName\"", "bài giảng.pdf");
    }

    @Test
    @DisplayName("422 is permanent and keeps the reason for the user")
    void ingest_whenDocumentIsUnreadable_throwsPermanentWithReason() {
        respond(422, """
                {"detail": "The PDF is password protected"}""");

        assertThatThrownBy(() -> client.ingest(command))
                .isInstanceOf(AiPermanentException.class)
                .hasMessage("The PDF is password protected");
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json", "{}", "{\"detail\": [{\"msg\": \"Field required\"}]}"})
    @DisplayName("422 without a usable reason falls back to a general message")
    void ingest_whenReasonIsMissing_throwsPermanentWithGeneralMessage(String body) {
        respond(422, body);

        assertThatThrownBy(() -> client.ingest(command))
                .isInstanceOf(AiPermanentException.class)
                .hasMessage("The document cannot be processed");
    }

    @ParameterizedTest
    @ValueSource(ints = {500, 503})
    @DisplayName("5xx is transient")
    void ingest_whenServiceFails_throwsTransient(int status) {
        respond(status, "Internal Server Error");

        assertThatThrownBy(() -> client.ingest(command)).isInstanceOf(AiTransientException.class);
    }

    @Test
    @DisplayName("other 4xx is a bug on our side, so it is neither permanent nor transient")
    void ingest_whenRequestIsInvalid_keepsOriginalException() {
        respond(400, "{}");

        assertThatThrownBy(() -> client.ingest(command)).isInstanceOf(RestClientResponseException.class);
    }

    @Test
    @DisplayName("a service that never answers is transient")
    void ingest_whenServiceHangs_throwsTransient() {
        server.createContext("/", exchange -> {
            try {
                testIsOver.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        assertThatThrownBy(() -> client.ingest(command)).isInstanceOf(AiTransientException.class);
    }

    @Test
    @DisplayName("a service that is not running is transient")
    void ingest_whenServiceIsDown_throwsTransient() {
        server.stop(0);

        assertThatThrownBy(() -> client.ingest(command)).isInstanceOf(AiTransientException.class);
    }

    @Test
    @DisplayName("deleteVectors calls the vectors of that document")
    void deleteVectors_whenServiceSucceeds_returnsNormally() {
        respond(204, null);

        assertThatCode(() -> client.deleteVectors(id)).doesNotThrowAnyException();

        assertThat(receivedRequest).isEqualTo("DELETE /documents/" + id + "/vectors");
    }

    private void respond(int status, String body) {
        server.createContext("/", exchange -> {
            receivedRequest = exchange.getRequestMethod() + " " + exchange.getRequestURI();
            receivedBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] response = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body == null ? -1 : response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
    }
}
