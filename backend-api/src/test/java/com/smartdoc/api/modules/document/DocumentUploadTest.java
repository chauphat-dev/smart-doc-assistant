package com.smartdoc.api.modules.document;

import com.smartdoc.api.TestcontainersConfiguration;
import com.smartdoc.api.modules.document.entities.Document;
import com.smartdoc.api.modules.document.enums.DocumentStatus;
import com.smartdoc.api.modules.document.repositories.DocumentRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Upload through every layer, with a real database and disk. The transaction is rolled back after each test.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("stub")
@AutoConfigureMockMvc
@Transactional
class DocumentUploadTest {

    private static final byte[] PDF = "%PDF-1.7 content".getBytes(StandardCharsets.UTF_8);

    @TempDir
    private static Path storageRoot;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private EntityManager entityManager;

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry registry) {
        registry.add("app.storage.root", () -> storageRoot.toString());
    }

    @Test
    @DisplayName("a valid upload is stored on disk and inserted as PROCESSING")
    void upload_whenFileIsValid_storesFileAndRecord() throws Exception {
        String location = mockMvc.perform(multipart("/api/v1/documents").file(file("../../etc/passwd.pdf", PDF)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.storageKey").doesNotExist())
                .andReturn().getResponse().getHeader("Location");

        entityManager.clear();
        UUID id = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        Document document = documentRepository.findById(id).orElseThrow();
        assertThat(document.getStatus()).isEqualTo(DocumentStatus.PROCESSING);
        assertThat(document.getTitle()).isEqualTo("../../etc/passwd.pdf");
        assertThat(storageRoot.resolve(document.getStorageKey())).hasBinaryContent(PDF);
    }

    @Test
    @DisplayName("a rejected upload leaves nothing behind")
    void upload_whenFileIsFake_storesNothing() throws Exception {
        long filesBefore = countStoredFiles();
        long recordsBefore = documentRepository.count();

        mockMvc.perform(multipart("/api/v1/documents").file(file("fake.pdf", "not a pdf".getBytes())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("File content is not a valid PDF"));

        assertThat(countStoredFiles()).isEqualTo(filesBefore);
        assertThat(documentRepository.count()).isEqualTo(recordsBefore);
    }

    private static long countStoredFiles() throws IOException {
        try (Stream<Path> files = Files.list(storageRoot)) {
            return files.count();
        }
    }

    private static MockMultipartFile file(String name, byte[] content) {
        return new MockMultipartFile("file", name, "application/pdf", content);
    }
}
