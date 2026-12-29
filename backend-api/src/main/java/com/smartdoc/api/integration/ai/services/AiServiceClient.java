package com.smartdoc.api.integration.ai.services;

import com.smartdoc.api.integration.ai.exceptions.AiPermanentException;
import com.smartdoc.api.integration.ai.exceptions.AiTransientException;
import com.smartdoc.api.integration.ai.records.IngestCommand;
import com.smartdoc.api.integration.ai.records.IngestResult;

import java.util.UUID;

public interface AiServiceClient {

    /**
     * Parses, chunks and embeds a document. Safe to call again for the same document.
     *
     * @throws AiPermanentException if the file cannot be processed
     * @throws AiTransientException if the service is temporarily unavailable
     */
    IngestResult ingest(IngestCommand command);

    void deleteVectors(UUID documentId);
}
