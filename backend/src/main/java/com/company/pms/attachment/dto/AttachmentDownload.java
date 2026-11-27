package com.company.pms.attachment.dto;

import java.io.InputStream;

public record AttachmentDownload(String fileName, String contentType, long sizeBytes,
                                 InputStream stream) {
}
