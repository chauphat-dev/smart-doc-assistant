package com.smartdoc.api.modules.document.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Component
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(@Value("${app.storage.root}") String root) {
        this.root = Path.of(root).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.root);
        } catch (IOException e) {
            throw new StorageException("Cannot create storage directory: " + this.root, e);
        }
    }

    @Override
    public String save(InputStream content) {
        String key = UUID.randomUUID().toString();
        Path target = resolve(key);
        try {
            Files.copy(content, target);
            return key;
        } catch (IOException e) {
            deletePartialFile(target, e);
            throw new StorageException("Cannot save file with key: " + key, e);
        }
    }

    @Override
    public Resource open(String key) {
        Path file = resolve(key);
        if (!Files.isRegularFile(file)) {
            throw new StorageException("Stored file not found with key: " + key);
        }
        return new FileSystemResource(file);
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new StorageException("Cannot delete file with key: " + key, e);
        }
    }

    private Path resolve(String key) {
        if (!isGeneratedKey(key)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return root.resolve(key);
    }

    // UUID.fromString also accepts short forms such as "1-1-1-1-1", so compare with the canonical form.
    private static boolean isGeneratedKey(String key) {
        if (key == null) {
            return false;
        }
        try {
            return UUID.fromString(key).toString().equals(key);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static void deletePartialFile(Path file, IOException cause) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            cause.addSuppressed(e);
        }
    }
}
