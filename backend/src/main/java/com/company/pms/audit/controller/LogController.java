package com.company.pms.audit.controller;

import com.company.pms.audit.dto.LogCapabilities;
import com.company.pms.audit.dto.LogItemDto;
import com.company.pms.audit.service.LogQueryService;
import com.company.pms.common.PageResult;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/logs")
@RequiredArgsConstructor
public class LogController {

    private final LogQueryService logQueryService;

    @GetMapping("/categories")
    public LogCapabilities categories() {
        return new LogCapabilities(logQueryService.allowedCategories());
    }

    @GetMapping
    public PageResult<LogItemDto> list(
            @RequestParam(required = false) String categories,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) Long actorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        List<String> requested = StringUtils.hasText(categories)
                ? Arrays.stream(categories.split(","))
                .map(String::trim).filter((item) -> !item.isEmpty()).toList()
                : List.of();
        return logQueryService.list(requested, projectId, actorId, from, to, keyword, page, size);
    }
}
