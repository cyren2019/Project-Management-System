package com.company.pms.attachment.dto;

import com.company.pms.common.dto.UserRef;
import java.time.OffsetDateTime;

public record AttachmentDto(
        Long id,
        String fileName,
        String contentType,
        Long sizeBytes,
        UserRef uploadedBy,
        OffsetDateTime createdAt) {
}
