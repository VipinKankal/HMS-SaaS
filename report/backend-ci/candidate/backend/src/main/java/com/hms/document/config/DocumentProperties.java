package com.hms.modules.document.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Document/file-storage configuration (§40, §58).
 *
 * <p>Metadata is persisted in the database; file content is written by a
 * {@link DocumentStorage} provider. Storage keys are always generated server-side.
 * Access is granted only through short-lived signed tokens, never public URLs.</p>
 */
@Component
@ConfigurationProperties(prefix = "hms.document")
public class DocumentProperties {

    /** Logical storage provider name persisted with each document (e.g. local, s3, gcs). */
    private String provider = "local";

    /** Root directory for the local filesystem provider. */
    private String storageRoot = System.getProperty("java.io.tmpdir") + "/hms-documents";

    /** GCS bucket name when hms.document.provider=gcs is configured. */
    private String storageBucketName;

    /** Lifetime in seconds of a generated download access token. */
    private long accessTokenTtlSeconds = 300;

    /** HMAC secret used to sign access tokens. When blank a random per-boot secret is used. */
    private String accessSecret = "";

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }

    public String getStorageRoot() { return storageRoot; }
    public void setStorageRoot(String storageRoot) { this.storageRoot = storageRoot; }

    public String getStorageBucketName() { return storageBucketName; }
    public void setStorageBucketName(String storageBucketName) { this.storageBucketName = storageBucketName; }

    public long getAccessTokenTtlSeconds() { return accessTokenTtlSeconds; }
    public void setAccessTokenTtlSeconds(long accessTokenTtlSeconds) { this.accessTokenTtlSeconds = accessTokenTtlSeconds; }

    public String getAccessSecret() { return accessSecret; }
    public void setAccessSecret(String accessSecret) { this.accessSecret = accessSecret; }
}
