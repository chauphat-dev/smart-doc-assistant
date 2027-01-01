package com.smartdoc.api.modules.document.cleanup;

import com.smartdoc.api.integration.ai.exceptions.AiTransientException;
import com.smartdoc.api.integration.ai.services.AiServiceClient;
import com.smartdoc.api.modules.document.events.DocumentDeletedEvent;
import com.smartdoc.api.modules.document.storage.FileStorage;
import com.smartdoc.api.modules.document.storage.StorageException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DocumentCleanupListenerTest {

    private final UUID id = UUID.randomUUID();
    private final DocumentDeletedEvent event = new DocumentDeletedEvent(id, "storage-key");

    @Mock
    private AiServiceClient aiServiceClient;

    @Mock
    private FileStorage fileStorage;

    @InjectMocks
    private DocumentCleanupListener listener;

    @Test
    @DisplayName("deletes both the vectors and the file")
    void onDeleted_deletesVectorsAndFile() {
        listener.onDeleted(event);

        verify(aiServiceClient).deleteVectors(id);
        verify(fileStorage).delete("storage-key");
    }

    @Test
    @DisplayName("the file is still deleted when the AI service is down")
    void onDeleted_whenVectorsCannotBeDeleted_stillDeletesFile() {
        doThrow(new AiTransientException("AI service is down")).when(aiServiceClient).deleteVectors(id);

        listener.onDeleted(event);

        verify(fileStorage).delete("storage-key");
    }

    @Test
    @DisplayName("a file that cannot be deleted is only logged")
    void onDeleted_whenFileCannotBeDeleted_doesNotThrow() {
        doThrow(new StorageException("Disk error")).when(fileStorage).delete("storage-key");

        assertThatCode(() -> listener.onDeleted(event)).doesNotThrowAnyException();

        verify(aiServiceClient).deleteVectors(id);
    }
}
