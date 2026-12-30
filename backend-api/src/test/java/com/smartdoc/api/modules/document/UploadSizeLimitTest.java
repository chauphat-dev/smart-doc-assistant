package com.smartdoc.api.modules.document;

import com.smartdoc.api.TestcontainersConfiguration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tomcat enforces the size limit, and MockMvc bypasses Tomcat, so this needs a real server.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.servlet.multipart.max-file-size=1KB",
                "spring.servlet.multipart.max-request-size=10KB"
        })
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("stub")
class UploadSizeLimitTest {

    @LocalServerPort
    private int port;

    @Test
    @DisplayName("a file over the limit returns 413 as ProblemDetail")
    void upload_whenFileIsTooLarge_returns413ProblemDetail() {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("file", new ByteArrayResource(new byte[2048]) {
            @Override
            public String getFilename() {
                return "large.pdf";
            }
        });

        ResponseEntity<String> response = RestClient.create("http://localhost:" + port)
                .post()
                .uri("/api/v1/documents")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(form)
                .retrieve()
                .onStatus(status -> status.isError(), (request, errorResponse) -> { })
                .toEntity(String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE.value());
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody()).contains("\"status\":413", "\"timestamp\"");
    }
}
