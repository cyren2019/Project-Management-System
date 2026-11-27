package com.company.pms.template.dto;

import com.company.pms.template.domain.TemplateField;
import java.util.List;

public record TemplateFieldDto(
        Long id,
        String fieldKey,
        String label,
        String fieldType,
        Boolean required,
        List<String> options,
        String helpText,
        Integer sortOrder) {

    public static TemplateFieldDto from(TemplateField field) {
        return new TemplateFieldDto(field.getId(), field.getFieldKey(), field.getLabel(),
                field.getFieldType(), field.getRequired(), field.getOptions(), field.getHelpText(),
                field.getSortOrder());
    }
}
