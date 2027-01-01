package com.smartdoc.api.modules.document.cleanup;


import com.smartdoc.api.integration.ai.services.AiServiceClient;
import com.smartdoc.api.modules.document.events.DocumentDeletedEvent;
import com.smartdoc.api.modules.document.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentCleanupListener {
    private final AiServiceClient aiServiceClient;
    private final FileStorage fileStorage;


    @Async("cleanupExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDeleted(DocumentDeletedEvent event) {
        try {
            aiServiceClient.deleteVectors(event.documentId());
        }
        catch (RuntimeException e) {
            log.warn("Vectors of document {} were not deleted", event.documentId(), e);
        }

        try {
            fileStorage.delete(event.storageKey());
        }
        catch (RuntimeException e) {
            log.warn("File {} of document {} was not deleted", event.storageKey(), event.documentId(), e);
        }
    }
}
