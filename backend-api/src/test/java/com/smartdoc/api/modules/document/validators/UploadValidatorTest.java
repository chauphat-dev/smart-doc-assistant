package com.smartdoc.api.modules.document.validators;

import com.smartdoc.api.common.exceptions.BadRequestException;
import com.smartdoc.api.modules.document.enums.DocumentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadValidatorTest {

    private static final byte[] PDF = "%PDF-1.7\n...".getBytes(StandardCharsets.UTF_8);
    private static final byte[] TXT = "Xin chào".getBytes(StandardCharsets.UTF_8);

    private final UploadValidator validator = new UploadValidator();

    @ParameterizedTest
    @ValueSource(strings = {"report.pdf", "REPORT.PDF", "báo cáo.v2.pdf", "../../etc/passwd.pdf"})
    @DisplayName("a PDF is recognised by extension (any case) and magic bytes")
    void validate_whenPdfIsValid_returnsPdf(String fileName) {
        assertThat(validator.validate(file(fileName, PDF), null)).isEqualTo(DocumentType.PDF);
    }

    @Test
    @DisplayName("a UTF-8 text file is recognised")
    void validate_whenTxtIsValid_returnsTxt() {
        assertThat(validator.validate(file("note.txt", TXT), "Ghi chú")).isEqualTo(DocumentType.TXT);
    }

    @Test
    @DisplayName("multi-byte characters split across read buffers are still valid UTF-8")
    void validate_whenTxtIsLargerThanBuffer_returnsTxt() {
        byte[] content = ("a" + "ế".repeat(50_000)).getBytes(StandardCharsets.UTF_8);

        assertThat(validator.validate(file("long.txt", content), null)).isEqualTo(DocumentType.TXT);
    }

    @Test
    @DisplayName("an empty file is rejected")
    void validate_whenFileIsEmpty_throwsBadRequest() {
        assertRejected(file("empty.pdf", new byte[0]), null, "empty");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("a missing file name is rejected")
    void validate_whenFileNameIsMissing_throwsBadRequest(String fileName) {
        assertRejected(file(fileName, PDF), null, "File name");
    }

    @Test
    @DisplayName("a file name is limited to 255 characters, the size of the DB column")
    void validate_checksFileNameLength() {
        assertThat(validator.validate(file("a".repeat(251) + ".pdf", PDF), null)).isEqualTo(DocumentType.PDF);
        assertRejected(file("a".repeat(252) + ".pdf", PDF), null, "File name");
    }

    @Test
    @DisplayName("a title is limited to 255 characters, the size of the DB column")
    void validate_checksTitleLength() {
        assertThat(validator.validate(file("a.pdf", PDF), "t".repeat(255))).isEqualTo(DocumentType.PDF);
        assertRejected(file("a.pdf", PDF), "t".repeat(256), "Title");
    }

    @Test
    @DisplayName("a NUL character in a name is rejected, because PostgreSQL cannot store it")
    void validate_whenNameContainsNul_throwsBadRequest() {
        assertRejected(file("a\0.pdf", PDF), null, "File name");
        assertRejected(file("a.pdf", PDF), "a\0b", "Title");
    }

    @ParameterizedTest
    @ValueSource(strings = {"report.docx", "photo.jpg", "report.pdf.exe", "pdf", "report"})
    @DisplayName("other file types are rejected even when the content is a PDF")
    void validate_whenExtensionIsNotSupported_throwsBadRequest(String fileName) {
        assertRejected(file(fileName, PDF), null, "Only PDF and TXT");
    }

    @ParameterizedTest
    @ValueSource(strings = {"just text", "%PDF", " %PDF-1.7"})
    @DisplayName("a .pdf file that does not start with %PDF- is rejected")
    void validate_whenPdfContentIsFake_throwsBadRequest(String content) {
        assertRejected(file("fake.pdf", content.getBytes(StandardCharsets.UTF_8)), null, "not a valid PDF");
    }

    @Test
    @DisplayName("a .txt file that is not UTF-8 is rejected")
    void validate_whenTxtIsNotUtf8_throwsBadRequest() {
        assertRejected(file("latin1.txt", "déjà".getBytes(StandardCharsets.ISO_8859_1)), null, "UTF-8");
    }

    @Test
    @DisplayName("a .txt file with a NUL character is rejected as binary, wherever it appears")
    void validate_whenTxtContainsNul_throwsBadRequest() {
        byte[] content = ("a".repeat(20_000) + "\0").getBytes(StandardCharsets.UTF_8);

        assertRejected(file("binary.txt", content), null, "UTF-8");
    }

    private void assertRejected(MultipartFile file, String title, String expectedMessage) {
        assertThatThrownBy(() -> validator.validate(file, title))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(expectedMessage);
    }

    // The client declares a wrong Content-Type on purpose: the validator must not rely on it.
    private static MultipartFile file(String fileName, byte[] content) {
        return new MockMultipartFile("file", fileName, "application/octet-stream", content);
    }
}
