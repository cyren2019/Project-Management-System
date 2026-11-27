package com.company.pms.template.dto;

import com.company.pms.template.domain.Template;
import java.time.OffsetDateTime;

public record TemplateSummaryDto(
        Long id,
        String name,
        Integer version,
        String status,
        OffsetDateTime publishedAt,
        int fieldCount) {

    public static TemplateSummaryDto from(Template template, int fieldCount) {
        return new TemplateSummaryDto(template.getId(), template.getName(), template.getVersion(),
                template.getStatus(), template.getPublishedAt(), fieldCount);
    }
}
