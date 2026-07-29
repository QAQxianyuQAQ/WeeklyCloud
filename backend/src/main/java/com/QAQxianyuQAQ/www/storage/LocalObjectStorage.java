package com.QAQxianyuQAQ.www.storage;

import com.QAQxianyuQAQ.www.config.AppProperties;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalObjectStorage implements ObjectStorage {
    private final Path root;

    public LocalObjectStorage(AppProperties properties) {
        this.root = Path.of(properties.storage().localDirectory()).toAbsolutePath().normalize();
    }

    @Override
    public void put(String objectKey, byte[] content, String contentType) {
        Path target = resolve(objectKey);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot store media", exception);
        }
    }

    @Override
    public URI readUrl(String objectKey, Duration ttl) {
        return URI.create("local://" + objectKey);
    }

    @Override
    public byte[] read(String objectKey) {
        try {
            return Files.readAllBytes(resolve(objectKey));
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read media", exception);
        }
    }

    @Override
    public void delete(String objectKey) {
        try {
            Files.deleteIfExists(resolve(objectKey));
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot delete media", exception);
        }
    }

    @Override public String region() { return "local"; }
    @Override public String bucket() { return "local-private"; }
    @Override public boolean local() { return true; }

    private Path resolve(String key) {
        Path value = root.resolve(key).normalize();
        if (!value.startsWith(root)) throw new IllegalArgumentException("Invalid object key");
        return value;
    }
}
