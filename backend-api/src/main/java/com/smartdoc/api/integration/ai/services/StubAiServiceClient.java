package com.smartdoc.api.integration.ai.services;

import com.smartdoc.api.integration.ai.records.IngestCommand;
import com.smartdoc.api.integration.ai.records.IngestResult;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Stands in for the Python service, so the backend can run without it.
 */
@Component
@Profile("stub")
public class StubAiServiceClient implements AiServiceClient {

    private static final int STUB_CHUNK_COUNT = 3;

    @Override
    public IngestResult ingest(IngestCommand command) {
        return new IngestResult(command.documentId(), STUB_CHUNK_COUNT);
    }

    @Override
    public void deleteVectors(UUID documentId) {
        // The stub stores no vectors.
    }
}
