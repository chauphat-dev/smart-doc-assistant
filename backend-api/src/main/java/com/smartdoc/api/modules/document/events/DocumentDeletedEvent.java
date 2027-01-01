package com.smartdoc.api.modules.document.events;

import java.util.UUID;

public record DocumentDeletedEvent(
        UUID documentId,
        String storageKey
) {
}
