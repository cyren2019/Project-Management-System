package com.company.pms.template.dto;

import com.company.pms.template.domain.Template;
import java.time.OffsetDateTime;
import java.util.List;

public record TemplateDto(
        Long id,
        String name,
        Integer version,
        String status,
        Long sourceTemplateId,
        OffsetDateTime publishedAt,
        List<TemplateFieldDto> fields) {

    public static TemplateDto from(Template template, List<TemplateFieldDto> fields) {
        return new TemplateDto(template.getId(), template.getName(), template.getVersion(),
                template.getStatus(), template.getSourceTemplateId(), template.getPublishedAt(), fields);
    }
}
