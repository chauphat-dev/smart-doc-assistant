package com.smartdoc.api.modules.document.ingest;

import com.smartdoc.api.integration.ai.exceptions.AiPermanentException;
import com.smartdoc.api.integration.ai.exceptions.AiTransientException;
import com.smartdoc.api.integration.ai.records.IngestCommand;
import com.smartdoc.api.integration.ai.records.IngestResult;
import com.smartdoc.api.integration.ai.services.AiServiceClient;
import com.smartdoc.api.modules.document.enums.DocumentType;
import com.smartdoc.api.modules.document.events.DocumentUploadedEvent;
import com.smartdoc.api.modules.document.services.DocumentStatusService;
import com.smartdoc.api.modules.document.storage.FileStorage;
import com.smartdoc.api.modules.document.storage.StorageException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IngestJobTest {

    private final UUID id = UUID.randomUUID();
    private final Resource content = new ByteArrayResource(new byte[0]);
    private final DocumentUploadedEvent event =
            new DocumentUploadedEvent(id, "storage-key", DocumentType.PDF, "a.pdf");
    private final IngestCommand command = new IngestCommand(id, DocumentType.PDF, "a.pdf", content);

    @Mock
    private FileStorage fileStorage;

    @Mock
    private AiServiceClient aiServiceClient;

    @Mock
    private DocumentStatusService statusService;

    @InjectMocks
    private IngestJob ingestJob;

    @Test
    @DisplayName("a successful ingest marks the document READY and keeps its vectors")
    void run_whenIngestSucceeds_marksReady() {
        when(fileStorage.open("storage-key")).thenReturn(content);
        when(aiServiceClient.ingest(command)).thenReturn(new IngestResult(id, 7));
        when(statusService.markReady(id, 7)).thenReturn(true);

        ingestJob.run(event);

        verify(aiServiceClient, never()).deleteVectors(any());
    }

    @Test
    @DisplayName("a file the AI service cannot process shows its reason to the user")
    void run_whenFileCannotBeProcessed_marksErrorWithReason() {
        when(fileStorage.open("storage-key")).thenReturn(content);
        when(aiServiceClient.ingest(command)).thenThrow(new AiPermanentException("PDF is encrypted"));

        ingestJob.run(event);

        verifyMarkedAsError("PDF is encrypted");
    }

    @Test
    @DisplayName("an unavailable AI service is reported without internal details")
    void run_whenAiServiceIsUnavailable_marksErrorWithoutDetails() {
        when(fileStorage.open("storage-key")).thenReturn(content);
        when(aiServiceClient.ingest(command)).thenThrow(new AiTransientException("connect to 10.0.0.5:8000 refused"));

        ingestJob.run(event);

        verifyMarkedAsError("AI service is temporarily unavailable");
    }

    @Test
    @DisplayName("an unexpected failure is reported without internal details")
    void run_whenFileCannotBeOpened_marksErrorWithoutDetails() {
        when(fileStorage.open("storage-key")).thenThrow(new StorageException("Missing file: storage-key"));

        ingestJob.run(event);

        verifyMarkedAsError("Unexpected error while processing the document");
        verifyNoInteractions(aiServiceClient);
    }

    @Test
    @DisplayName("vectors are removed when the document is gone by the time ingest finishes")
    void run_whenResultIsTooLate_deletesVectors() {
        when(fileStorage.open("storage-key")).thenReturn(content);
        when(aiServiceClient.ingest(command)).thenReturn(new IngestResult(id, 7));
        when(statusService.markReady(id, 7)).thenReturn(false);

        ingestJob.run(event);

        verify(aiServiceClient).deleteVectors(id);
    }

    private void verifyMarkedAsError(String message) {
        verify(statusService).markError(id, message);
        verify(statusService, never()).markReady(any(), anyInt());
    }
}
