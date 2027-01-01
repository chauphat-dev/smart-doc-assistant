package com.smartdoc.api.modules.document.services;

import com.smartdoc.api.modules.document.repositories.DocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Ends the PROCESSING state. Each method returns false, and changes nothing, when the document
 * has been deleted or is no longer PROCESSING.
 * <p>
 * REQUIRES_NEW because these are also called right after another transaction commits: joining that
 * finished transaction would mean the update is never committed.
 */
@Service
@RequiredArgsConstructor
public class DocumentStatusService {

    private final DocumentRepository documentRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markReady(UUID id, int chunkCount) {
        return documentRepository.markReady(id, chunkCount, LocalDateTime.now()) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean markError(UUID id, String message) {
        return documentRepository.markError(id, message, LocalDateTime.now()) == 1;
    }
}
