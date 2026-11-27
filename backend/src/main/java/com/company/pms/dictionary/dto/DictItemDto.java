package com.company.pms.dictionary.dto;

import com.company.pms.dictionary.domain.DictItem;

public record DictItemDto(
        Long id,
        String category,
        String code,
        String label,
        String color,
        Integer sortOrder,
        Boolean enabled) {

    public static DictItemDto from(DictItem item) {
        return new DictItemDto(item.getId(), item.getCategory(), item.getCode(), item.getLabel(),
                item.getColor(), item.getSortOrder(), item.getEnabled());
    }
}
