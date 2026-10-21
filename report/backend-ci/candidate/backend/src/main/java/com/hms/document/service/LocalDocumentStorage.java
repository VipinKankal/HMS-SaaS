package com.hms.modules.document.service;


import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import com.hms.common.exception.ExternalServiceException;
import com.hms.modules.document.config.DocumentProperties;
import com.hms.modules.document.DocumentStorage;
/**
 * Local filesystem {@link DocumentStorage} provider. Keys are restricted to a configured
 * root directory; path traversal is rejected. A production deployment can replace this
 * bean with an object-store adapter without changing the document service.
 */
@Component
public class LocalDocumentStorage implements DocumentStorage {

    private static final String STORAGE_ERROR_CODE = "DOCUMENT_STORAGE_ERROR";

    private final Path root;
    private final String provider;

    public LocalDocumentStorage(DocumentProperties properties) {
        this.root = Path.of(properties.getStorageRoot()).toAbsolutePath().normalize();
        this.provider = properties.getProvider() == null ? "local" : properties.getProvider();
        try {
            Files.createDirectories(root);
        } catch (IOException exception) {
            throw new IllegalStateException("Document storage root could not be created", exception);
        }
    }

    @Override
    public String providerName() {
        return provider;
    }

    @Override
    public void store(String storageKey, byte[] content) {
        Path target = resolve(storageKey);
        try {
            Files.createDirectories(target.getParent());
            Path temp = target.resolveSibling(target.getFileName() + "." + UUID.randomUUID() + ".tmp");
            Files.write(temp, content);
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new ExternalServiceException(STORAGE_ERROR_CODE, "Document content could not be stored");
        }
    }

    @Override
    public byte[] retrieve(String storageKey) {
        Path target = resolve(storageKey);
        if (!Files.exists(target)) {
            throw new ExternalServiceException(STORAGE_ERROR_CODE, "Document content is not available");
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException exception) {
            throw new ExternalServiceException(STORAGE_ERROR_CODE, "Document content could not be read");
        }
    }

    @Override
    public boolean exists(String storageKey) {
        return Files.exists(resolve(storageKey));
    }

    @Override
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException exception) {
            throw new ExternalServiceException(STORAGE_ERROR_CODE, "Document content could not be removed");
        }
    }

    private Path resolve(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new ExternalServiceException(STORAGE_ERROR_CODE, "Document storage key is missing");
        }
        Path resolved = root.resolve(storageKey).normalize();
        if (!resolved.startsWith(root)) {
            throw new ExternalServiceException(STORAGE_ERROR_CODE, "Document storage key is invalid");
        }
        return resolved;
    }
}
