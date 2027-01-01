package com.smartdoc.api.modules.document.events;

import com.smartdoc.api.modules.document.enums.DocumentType;

import java.util.UUID;

public record DocumentUploadedEvent(
        UUID documentId,
        String storageKey,
        DocumentType docType,
        String fileName
) {
}
