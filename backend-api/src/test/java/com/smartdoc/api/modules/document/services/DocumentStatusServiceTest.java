package com.smartdoc.api.modules.document.services;

import com.smartdoc.api.TestcontainersConfiguration;
import com.smartdoc.api.modules.document.entities.Document;
import com.smartdoc.api.modules.document.enums.DocumentStatus;
import com.smartdoc.api.modules.document.enums.DocumentType;
import com.smartdoc.api.modules.document.repositories.DocumentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Needs a real database: a mock cannot prove what a conditional UPDATE does.
 * Not @Transactional, because REQUIRES_NEW would not see rows that the test has not committed.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("stub")
class DocumentStatusServiceTest {

    @Autowired
    private DocumentStatusService statusService;

    @Autowired
    private DocumentRepository documentRepository;

    @AfterEach
    void cleanUp() {
        documentRepository.deleteAll();
    }

    @Test
    @DisplayName("PROCESSING becomes READY with its chunk count and a new updatedAt")
    void markReady_whenProcessing_updatesDocument() {
        Document before = insert(DocumentStatus.PROCESSING);

        assertThat(statusService.markReady(before.getId(), 24)).isTrue();

        Document after = reload(before.getId());
        assertThat(after.getStatus()).isEqualTo(DocumentStatus.READY);
        assertThat(after.getChunkCount()).isEqualTo(24);
        assertThat(after.getUpdatedAt()).isAfter(before.getUpdatedAt());
    }

    @Test
    @DisplayName("PROCESSING becomes ERROR with its message and a new updatedAt")
    void markError_whenProcessing_updatesDocument() {
        Document before = insert(DocumentStatus.PROCESSING);

        assertThat(statusService.markError(before.getId(), "PDF is encrypted")).isTrue();

        Document after = reload(before.getId());
        assertThat(after.getStatus()).isEqualTo(DocumentStatus.ERROR);
        assertThat(after.getErrorMessage()).isEqualTo("PDF is encrypted");
        assertThat(after.getUpdatedAt()).isAfter(before.getUpdatedAt());
    }

    @ParameterizedTest
    @EnumSource(value = DocumentStatus.class, names = "PROCESSING", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("a late result never overwrites a document that is no longer PROCESSING")
    void mark_whenNotProcessing_changesNothing(DocumentStatus status) {
        UUID id = insert(status).getId();

        assertThat(statusService.markReady(id, 24)).isFalse();
        assertThat(statusService.markError(id, "late error")).isFalse();

        Document after = reload(id);
        assertThat(after.getStatus()).isEqualTo(status);
        assertThat(after.getChunkCount()).isZero();
        assertThat(after.getErrorMessage()).isNull();
    }

    @Test
    @DisplayName("a late result never brings a deleted document back")
    void mark_whenDeleted_doesNotRecreateDocument() {
        UUID id = insert(DocumentStatus.PROCESSING).getId();
        documentRepository.deleteById(id);

        assertThat(statusService.markReady(id, 24)).isFalse();
        assertThat(statusService.markError(id, "late error")).isFalse();

        assertThat(documentRepository.existsById(id)).isFalse();
    }

    private Document insert(DocumentStatus status) {
        UUID id = documentRepository.save(Document.builder()
                .fileName("a.pdf")
                .storageKey(UUID.randomUUID().toString())
                .docType(DocumentType.PDF)
                .status(status)
                .build()).getId();
        return reload(id);
    }

    private Document reload(UUID id) {
        return documentRepository.findById(id).orElseThrow();
    }
}
