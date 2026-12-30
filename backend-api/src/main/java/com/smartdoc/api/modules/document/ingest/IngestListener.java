package com.smartdoc.api.modules.document.ingest;

import com.smartdoc.api.modules.document.events.DocumentUploadedEvent;
import com.smartdoc.api.modules.document.services.DocumentStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Hands an uploaded document to the background once its row is committed. Before that, the ingest thread
 * could not see the row.
 * <p>
 * Separate from {@link IngestJob} because @Async only works on calls that come from another bean.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IngestListener {

    private final IngestJob ingestJob;
    private final DocumentStatusService statusService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUploaded(DocumentUploadedEvent event) {
        try {
            ingestJob.run(event);
        } catch (TaskRejectedException e) {
            // Spring only logs exceptions thrown after a commit, so the document would stay in PROCESSING.
            log.warn("Ingest queue is full, rejected document {}", event.documentId());
            statusService.markError(event.documentId(), "Server is busy, please upload again later");
        }
    }
}
