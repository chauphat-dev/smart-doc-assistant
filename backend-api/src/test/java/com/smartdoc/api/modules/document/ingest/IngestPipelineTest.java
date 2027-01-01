package com.smartdoc.api.modules.document.ingest;

import com.smartdoc.api.TestcontainersConfiguration;
import com.smartdoc.api.integration.ai.exceptions.AiPermanentException;
import com.smartdoc.api.integration.ai.exceptions.AiTransientException;
import com.smartdoc.api.integration.ai.records.IngestCommand;
import com.smartdoc.api.integration.ai.records.IngestResult;
import com.smartdoc.api.integration.ai.services.AiServiceClient;
import com.smartdoc.api.modules.document.entities.Document;
import com.smartdoc.api.modules.document.enums.DocumentStatus;
import com.smartdoc.api.modules.document.repositories.DocumentRepository;
import com.smartdoc.api.modules.document.services.DocumentStatusService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.invocation.InvocationOnMock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * From the upload request to the final status, across both threads.
 * Not @Transactional: a rolled back transaction never commits, so the ingest would never start.
 * One thread and one queue slot, so the third upload in a row is rejected.
 */
@SpringBootTest(properties = {"app.ingest.threads=1", "app.ingest.queue-capacity=1"})
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class IngestPipelineTest {

    @TempDir
    private static Path storageRoot;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private DocumentStatusService statusService;

    @Autowired
    private ThreadPoolTaskExecutor ingestExecutor;

    @MockitoBean
    private AiServiceClient aiServiceClient;

    private final CountDownLatch aiMayFinish = new CountDownLatch(1);

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) {
        registry.add("app.storage.root", () -> storageRoot.toString());
    }

    @AfterEach
    void cleanUp() {
        aiMayFinish.countDown();
        await().until(() -> ingestExecutor.getActiveCount() == 0
                && ingestExecutor.getThreadPoolExecutor().getQueue().isEmpty());
        documentRepository.deleteAll();
    }

    @Test
    @DisplayName("an uploaded document becomes READY with its chunk count")
    void upload_whenIngestSucceeds_becomesReady() throws Exception {
        when(aiServiceClient.ingest(any())).thenAnswer(call -> resultOf(call.getArgument(0)));

        UUID id = upload();

        awaitStatus(id, DocumentStatus.READY);
        assertThat(find(id).getChunkCount()).isEqualTo(7);
    }

    @Test
    @DisplayName("a document that cannot be processed becomes ERROR with the reason")
    void upload_whenIngestFails_becomesError() throws Exception {
        when(aiServiceClient.ingest(any())).thenThrow(new AiPermanentException("PDF is encrypted"));

        UUID id = upload();

        awaitStatus(id, DocumentStatus.ERROR);
        assertThat(find(id).getErrorMessage()).isEqualTo("PDF is encrypted");
    }

    @Test
    @DisplayName("the upload response does not wait for the AI service")
    void upload_whenIngestIsSlow_returnsWhileStillProcessing() throws Exception {
        blockAiService();

        UUID id = upload();

        assertThat(find(id).getStatus()).isEqualTo(DocumentStatus.PROCESSING);
        aiMayFinish.countDown();
        awaitStatus(id, DocumentStatus.READY);
    }

    @Test
    @DisplayName("a document deleted during ingest stays deleted and its vectors are removed")
    void delete_whenIngestIsStillRunning_leavesNothingBehind() throws Exception {
        blockAiService();
        UUID id = upload();
        await().untilAsserted(() -> verify(aiServiceClient).ingest(any()));

        statusService.markError(id, "Took too long");
        mockMvc.perform(delete("/api/v1/documents/{id}", id)).andExpect(status().isNoContent());
        await().untilAsserted(() -> verify(aiServiceClient).deleteVectors(id));
        aiMayFinish.countDown();

        // The late job may have written new vectors after that first cleanup, so it has to clean up again.
        await().untilAsserted(() -> verify(aiServiceClient, times(2)).deleteVectors(id));
        assertThat(documentRepository.existsById(id)).isFalse();
    }

    @Test
    @DisplayName("an upload that does not fit in the queue becomes ERROR instead of staying PROCESSING")
    void upload_whenQueueIsFull_becomesError() throws Exception {
        blockAiService();
        UUID running = upload();
        UUID queued = upload();

        UUID rejected = upload();

        assertThat(find(rejected).getStatus()).isEqualTo(DocumentStatus.ERROR);
        assertThat(find(rejected).getErrorMessage()).isEqualTo("Server is busy, please try again later");
        aiMayFinish.countDown();
        awaitStatus(running, DocumentStatus.READY);
        awaitStatus(queued, DocumentStatus.READY);
    }

    @Test
    @DisplayName("a failed document can be retried once, and becomes READY without the old error")
    void retry_whenDocumentIsInError_ingestsItAgain() throws Exception {
        when(aiServiceClient.ingest(any()))
                .thenThrow(new AiTransientException("AI service is down"))
                .thenAnswer(this::answerWhenAllowed);
        UUID id = upload();
        awaitStatus(id, DocumentStatus.ERROR);

        mockMvc.perform(post("/api/v1/documents/{id}/retry", id))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(jsonPath("$.errorMessage").isEmpty());
        mockMvc.perform(post("/api/v1/documents/{id}/retry", id)).andExpect(status().isConflict());

        aiMayFinish.countDown();
        awaitStatus(id, DocumentStatus.READY);
        assertThat(find(id).getErrorMessage()).isNull();
        verify(aiServiceClient, times(2)).ingest(any());
    }

    @Test
    @DisplayName("a READY document cannot be retried")
    void retry_whenDocumentIsReady_returnsConflict() throws Exception {
        when(aiServiceClient.ingest(any())).thenAnswer(call -> resultOf(call.getArgument(0)));
        UUID id = upload();
        awaitStatus(id, DocumentStatus.READY);

        mockMvc.perform(post("/api/v1/documents/{id}/retry", id)).andExpect(status().isConflict());

        assertThat(find(id).getStatus()).isEqualTo(DocumentStatus.READY);
    }

    private void blockAiService() {
        when(aiServiceClient.ingest(any())).thenAnswer(this::answerWhenAllowed);
    }

    // The timeout keeps a broken, synchronous pipeline from hanging the test: it fails instead.
    private IngestResult answerWhenAllowed(InvocationOnMock call) throws InterruptedException {
        aiMayFinish.await(5, TimeUnit.SECONDS);
        return resultOf(call.getArgument(0));
    }

    private static IngestResult resultOf(IngestCommand command) {
        return new IngestResult(command.documentId(), 7);
    }

    private UUID upload() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "a.pdf", "application/pdf", "%PDF-1.7 content".getBytes(StandardCharsets.UTF_8));
        String location = mockMvc.perform(multipart("/api/v1/documents").file(file))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        return UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
    }

    private void awaitStatus(UUID id, DocumentStatus expected) {
        await().untilAsserted(() -> assertThat(find(id).getStatus()).isEqualTo(expected));
    }

    private Document find(UUID id) {
        return documentRepository.findById(id).orElseThrow();
    }
}
