package com.company.pms.audit.dto;

import java.util.List;

/** 当前用户在日志中心可见的分类。 */
public record LogCapabilities(List<String> categories) {
}
