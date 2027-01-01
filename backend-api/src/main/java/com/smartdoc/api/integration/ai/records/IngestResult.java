package com.smartdoc.api.integration.ai.records;

import java.util.UUID;

public record IngestResult(
        UUID documentId,
        int chunkCount
) {
}
