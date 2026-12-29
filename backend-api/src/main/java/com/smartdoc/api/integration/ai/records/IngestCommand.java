package com.smartdoc.api.integration.ai.records;

import com.smartdoc.api.modules.document.enums.DocumentType;
import org.springframework.core.io.Resource;

import java.util.UUID;

// fileName is the user's original name: content.getFilename() would return the storage key instead.
public record IngestCommand(
        UUID documentId,
        DocumentType docType,
        String fileName,
        Resource content
) {
}
