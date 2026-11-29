package com.company.pms.dashboard.controller;

import com.company.pms.dashboard.dto.DashboardActivityDto;
import com.company.pms.dashboard.dto.DashboardSummary;
import com.company.pms.dashboard.service.DashboardService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public DashboardSummary summary() {
        return dashboardService.summary();
    }

    @GetMapping("/activities")
    public List<DashboardActivityDto> activities(@RequestParam(defaultValue = "30") int limit) {
        return dashboardService.activities(limit);
    }
}
