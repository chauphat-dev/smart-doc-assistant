package com.smartdoc.api.modules.document.validators;

import com.smartdoc.api.common.exceptions.BadRequestException;
import com.smartdoc.api.modules.document.enums.DocumentType;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/**
 * Checks an upload before anything is written to disk or to the database.
 * The Content-Type header is ignored on purpose: the client sets it, so it proves nothing.
 */
@Component
public class UploadValidator {

    private static final int MAX_NAME_LENGTH = 255; // VARCHAR(255) in the document table
    private static final byte[] PDF_MAGIC_BYTES = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    public DocumentType validate(MultipartFile file, String title) {
        if (file.isEmpty()) {
            throw new BadRequestException("File is empty");
        }
        validateFileName(file.getOriginalFilename());
        if (title != null) {
            validateStorableText("Title", title);
        }

        DocumentType type = typeFromExtension(file.getOriginalFilename());
        validateContent(file, type);
        return type;
    }

    private static void validateFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new BadRequestException("File name is missing");
        }
        validateStorableText("File name", fileName);
    }

    private static void validateStorableText(String field, String value) {
        if (value.length() > MAX_NAME_LENGTH) {
            throw new BadRequestException(field + " must be at most " + MAX_NAME_LENGTH + " characters");
        }
        if (value.indexOf('\0') >= 0) {
            throw new BadRequestException(field + " contains an invalid character");
        }
    }

    private static DocumentType typeFromExtension(String fileName) {
        String lowerCaseName = fileName.toLowerCase(Locale.ROOT);
        if (lowerCaseName.endsWith(".pdf")) {
            return DocumentType.PDF;
        }
        if (lowerCaseName.endsWith(".txt")) {
            return DocumentType.TXT;
        }
        throw new BadRequestException("Only PDF and TXT files are supported");
    }

    private static void validateContent(MultipartFile file, DocumentType type) {
        try (InputStream content = file.getInputStream()) {
            if (type == DocumentType.PDF && !startsWithPdfMagicBytes(content)) {
                throw new BadRequestException("File content is not a valid PDF");
            }
            if (type == DocumentType.TXT && !isUtf8Text(content)) {
                throw new BadRequestException("Text file must be UTF-8 encoded");
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read uploaded file", e);
        }
    }

    private static boolean startsWithPdfMagicBytes(InputStream content) throws IOException {
        return Arrays.equals(content.readNBytes(PDF_MAGIC_BYTES.length), PDF_MAGIC_BYTES);
    }

    // A decoder from newDecoder() reports malformed bytes; passing the charset itself would silently replace them.
    private static boolean isUtf8Text(InputStream content) throws IOException {
        Reader reader = new BufferedReader(new InputStreamReader(content, StandardCharsets.UTF_8.newDecoder()));
        try {
            int character;
            while ((character = reader.read()) != -1) {
                if (character == '\0') {
                    return false;
                }
            }
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }
}
