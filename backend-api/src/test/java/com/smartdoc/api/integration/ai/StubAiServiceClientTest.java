package com.smartdoc.api.integration.ai;

import com.smartdoc.api.integration.ai.records.IngestCommand;
import com.smartdoc.api.integration.ai.records.IngestResult;
import com.smartdoc.api.integration.ai.services.AiServiceClient;
import com.smartdoc.api.integration.ai.services.StubAiServiceClient;
import com.smartdoc.api.modules.document.enums.DocumentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ByteArrayResource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StubAiServiceClientTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(StubAiServiceClient.class);

    @Test
    @DisplayName("ingest succeeds for the document it was given")
    void ingest_returnsResultForSameDocument() {
        UUID documentId = UUID.randomUUID();
        IngestCommand command = new IngestCommand(
                documentId, DocumentType.PDF, "a.pdf", new ByteArrayResource(new byte[]{1}));

        IngestResult result = new StubAiServiceClient().ingest(command);

        assertThat(result.documentId()).isEqualTo(documentId);
        assertThat(result.chunkCount()).isPositive();
    }

    @Test
    @DisplayName("the stub is only a bean when the stub profile is active")
    void stub_isRegisteredOnlyWithStubProfile() {
        contextRunner.run(context ->
                assertThat(context).doesNotHaveBean(AiServiceClient.class));
        contextRunner.withPropertyValues("spring.profiles.active=stub").run(context ->
                assertThat(context).hasSingleBean(AiServiceClient.class));
    }
}
