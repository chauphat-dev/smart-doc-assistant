package com.smartdoc.api.integration.ai.services;

import com.smartdoc.api.integration.ai.exceptions.AiPermanentException;
import com.smartdoc.api.integration.ai.exceptions.AiTransientException;
import com.smartdoc.api.integration.ai.records.IngestCommand;
import com.smartdoc.api.integration.ai.records.IngestResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Calls the Python service. The error contract is in ai-service/NOTES.md (D15).
 */
@Component
@Profile("!stub")
public class HttpAiServiceClient implements AiServiceClient {

    private static final int UNREADABLE_DOCUMENT = 422;

    private final RestClient restClient;

    public HttpAiServiceClient(
            @Value("${app.ai.base-url}") String baseUrl,
            @Value("${app.ai.connect-timeout}") Duration connectTimeout,
            @Value("${app.ai.read-timeout}") Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1) // uvicorn does not support HTTP/2
                .connectTimeout(connectTimeout)
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
    }

    @Override
    public IngestResult ingest(IngestCommand command) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", command.content());
        form.add("documentId", command.documentId().toString());
        form.add("docType", command.docType().name());
        form.add("fileName", command.fileName());

        return call(() -> restClient.post()
                .uri("/ingest")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .body(IngestResult.class));
    }

    @Override
    public void deleteVectors(UUID documentId) {
        call(() -> restClient.delete()
                .uri("/documents/{documentId}/vectors", documentId)
                .retrieve()
                .toBodilessEntity());
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException e) {
            throw new AiTransientException("Cannot reach the AI service", e);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == UNREADABLE_DOCUMENT) {
                throw new AiPermanentException(reasonFrom(e), e);
            }
            if (e.getStatusCode().is5xxServerError()) {
                throw new AiTransientException("AI service failed with status " + e.getStatusCode().value(), e);
            }
            throw e; // any other status means that the two services disagree on the contract, which is a bug
        }
    }

    private static String reasonFrom(RestClientResponseException e) {
        String fallback = "The document cannot be processed";
        try {
            ErrorBody body = e.getResponseBodyAs(ErrorBody.class);
            return body == null || body.detail() == null ? fallback : body.detail();
        } catch (RestClientException unreadableBody) {
            return fallback;
        }
    }

    private record ErrorBody(String detail) {
    }
}
