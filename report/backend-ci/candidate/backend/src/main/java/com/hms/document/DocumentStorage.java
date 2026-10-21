package com.hms.modules.document;

/**
 * Object/file storage abstraction (§40, §58). Implementations persist opaque
 * byte content under a server-generated key; the database never stores the bytes.
 */
public interface DocumentStorage {

    /** Provider name persisted alongside the document metadata. */
    String providerName();

    /** Writes {@code content} under {@code storageKey}, replacing any existing object. */
    void store(String storageKey, byte[] content);

    /** Reads the object stored under {@code storageKey}. */
    byte[] retrieve(String storageKey);

    /** Returns whether an object exists for {@code storageKey}. */
    boolean exists(String storageKey);

    /** Removes the object stored under {@code storageKey} if present. */
    void delete(String storageKey);
}
