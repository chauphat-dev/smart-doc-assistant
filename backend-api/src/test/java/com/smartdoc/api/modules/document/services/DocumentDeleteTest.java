package com.smartdoc.api.modules.document.services;

import com.smartdoc.api.TestcontainersConfiguration;
import com.smartdoc.api.common.exceptions.ConflictException;
import com.smartdoc.api.common.exceptions.NotFoundException;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("stub")
class DocumentDeleteTest {

    @Autowired
    private DocumentService documentService;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("delete from conversation");
        documentRepository.deleteAll();
    }

    @ParameterizedTest
    @EnumSource(value = DocumentStatus.class, names = "PROCESSING", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("a document that is not PROCESSING is deleted")
    void deleteById_whenNotProcessing_deletesDocument(DocumentStatus status) {
        UUID id = insert(status);

        documentService.deleteById(id);

        assertThat(documentRepository.existsById(id)).isFalse();
    }

    @Test
    @DisplayName("a PROCESSING document is kept and reported as a conflict")
    void deleteById_whenProcessing_keepsDocument() {
        UUID id = insert(DocumentStatus.PROCESSING);

        assertThatThrownBy(() -> documentService.deleteById(id)).isInstanceOf(ConflictException.class);

        assertThat(documentRepository.existsById(id)).isTrue();
    }

    @Test
    @DisplayName("an unknown document is reported as not found")
    void deleteById_whenMissing_throwsNotFound() {
        assertThatThrownBy(() -> documentService.deleteById(UUID.randomUUID())).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("deleting a document removes its conversation links but keeps the conversation")
    void deleteById_whenLinkedToConversation_removesOnlyTheLink() {
        UUID documentId = insert(DocumentStatus.READY);
        UUID conversationId = UUID.randomUUID();
        jdbcTemplate.update("insert into conversation (id, created_at) values (?, now())", conversationId);
        jdbcTemplate.update("insert into conversation_documents (conversation_id, document_id) values (?, ?)",
                conversationId, documentId);

        documentService.deleteById(documentId);

        assertThat(count("conversation_documents")).isZero();
        assertThat(count("conversation")).isEqualTo(1);
    }

    private int count(String table) {
        return jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class);
    }

    private UUID insert(DocumentStatus status) {
        return documentRepository.save(Document.builder()
                .fileName("a.pdf")
                .storageKey(UUID.randomUUID().toString())
                .docType(DocumentType.PDF)
                .status(status)
                .build()).getId();
    }
}
