package com.smartdoc.api.modules.document.storage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageTest {

    private static final byte[] CONTENT = "%PDF-1.7 nội dung".getBytes(StandardCharsets.UTF_8);

    @TempDir
    private Path tempDir;

    private Path root;
    private LocalFileStorage storage;

    @BeforeEach
    void setUp() {
        root = tempDir.resolve("uploads");
        storage = new LocalFileStorage(root.toString());
    }

    @Test
    @DisplayName("save then open returns exactly the same bytes")
    void save_thenOpen_returnsSameBytes() throws IOException {
        String key = storage.save(new ByteArrayInputStream(CONTENT));

        assertThat(storage.open(key).getContentAsByteArray()).isEqualTo(CONTENT);
    }

    @Test
    @DisplayName("saving the same content twice gives two independent files")
    void save_twice_returnsDifferentKeys() {
        String first = storage.save(new ByteArrayInputStream(CONTENT));
        String second = storage.save(new ByteArrayInputStream(CONTENT));

        storage.delete(first);

        assertThat(second).isNotEqualTo(first);
        assertThat(storage.open(second).exists()).isTrue();
    }

    @Test
    @DisplayName("a stream that breaks midway throws and leaves no partial file")
    void save_whenStreamFails_leavesNoPartialFile() throws IOException {
        InputStream broken = new InputStream() {
            private int served = 0;

            @Override
            public int read() throws IOException {
                if (served++ < 10) {
                    return 'a';
                }
                throw new IOException("connection reset");
            }

            @Override
            public int read(byte[] buffer, int offset, int length) throws IOException {
                buffer[offset] = (byte) read();
                return 1;
            }
        };

        assertThatThrownBy(() -> storage.save(broken))
                .isInstanceOf(StorageException.class)
                .hasRootCauseMessage("connection reset");
        try (Stream<Path> files = Files.list(root)) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    @DisplayName("open after delete fails with a clear error")
    void open_afterDelete_throwsStorageException() {
        String key = storage.save(new ByteArrayInputStream(CONTENT));
        storage.delete(key);

        assertThatThrownBy(() -> storage.open(key))
                .isInstanceOf(StorageException.class)
                .hasMessageContaining(key);
    }

    @Test
    @DisplayName("deleting a file that is already gone is not an error")
    void delete_whenFileIsMissing_doesNothing() {
        assertThatCode(() -> storage.delete(UUID.randomUUID().toString())).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "../secret.txt", "../../etc/passwd", "/etc/passwd", "report.pdf", "1-1-1-1-1"})
    @DisplayName("a key the storage did not generate is rejected before touching the disk")
    void openAndDelete_withForeignKey_areRejected(String key) throws IOException {
        Path outside = Files.writeString(tempDir.resolve("secret.txt"), "secret");

        assertThatThrownBy(() -> storage.open(key)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.delete(key)).isInstanceOf(IllegalArgumentException.class);
        assertThat(outside).exists();
    }
}
