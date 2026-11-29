package com.company.pms.project.dto;

import com.company.pms.common.dto.UserRef;
import java.time.OffsetDateTime;

/** 项目属性里的「变更记录」条目。 */
public record ProjectActivityDto(
        Long id,
        String action,
        UserRef actor,
        String summary,
        OffsetDateTime createdAt) {
}
