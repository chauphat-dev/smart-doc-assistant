package com.smartdoc.api.modules.document.ingest;

import com.smartdoc.api.integration.ai.exceptions.AiPermanentException;
import com.smartdoc.api.integration.ai.exceptions.AiTransientException;
import com.smartdoc.api.integration.ai.records.IngestCommand;
import com.smartdoc.api.integration.ai.records.IngestResult;
import com.smartdoc.api.integration.ai.services.AiServiceClient;
import com.smartdoc.api.modules.document.events.DocumentUploadedEvent;
import com.smartdoc.api.modules.document.services.DocumentStatusService;
import com.smartdoc.api.modules.document.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Not @Transactional: ingest can take minutes, and a transaction would hold a database connection all that time.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IngestJob {

    private final FileStorage fileStorage;
    private final AiServiceClient aiServiceClient;
    private final DocumentStatusService statusService;

    @Async("ingestExecutor")
    public void run(DocumentUploadedEvent event) {
        UUID id = event.documentId();
        log.info("Ingest started: {}", id);

        IngestResult result;
        try {
            result = aiServiceClient.ingest(new IngestCommand(
                    id, event.docType(), event.fileName(), fileStorage.open(event.storageKey())));
        } catch (AiPermanentException e) {
            log.warn("Document {} cannot be processed: {}", id, e.getMessage());
            statusService.markError(id, e.getMessage());
            return;
        } catch (AiTransientException e) {
            log.warn("AI service is unavailable for document {}", id, e);
            statusService.markError(id, "AI service is temporarily unavailable");
            return;
        } catch (RuntimeException e) {
            // No caller is left to receive this, so an uncaught error would leave the document in PROCESSING.
            log.error("Ingest failed for document {}", id, e);
            statusService.markError(id, "Unexpected error while processing the document");
            return;
        }

        if (statusService.markReady(id, result.chunkCount())) {
            log.info("Ingest finished: {}, {} chunks", id, result.chunkCount());
        } else {
            log.warn("Document {} was deleted or is no longer PROCESSING, removing its vectors", id);
            aiServiceClient.deleteVectors(id);
        }
    }
}
