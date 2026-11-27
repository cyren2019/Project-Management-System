package com.company.pms.attachment.service;

import java.io.InputStream;

/**
 * Storage abstraction for attachments. The default implementation targets any
 * S3-compatible endpoint (MinIO); a local filesystem backend is available for
 * single-server deployments where an object store is not provided.
 */
public interface FileStorage {

    void put(String objectKey, InputStream stream, long size, String contentType);

    InputStream get(String objectKey);

    void remove(String objectKey);
}
