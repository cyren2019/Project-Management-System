package com.company.pms.dashboard.dto;

import java.util.List;
import java.util.Map;

public record DashboardSummary(
        long totalProjects,
        long inProgress,
        long completed,
        long overdueMilestones,
        long dueIn7Days,
        long dueIn30Days,
        Map<String, Long> statusCounts,
        List<ProjectProgressItem> projectProgress,
        List<OverdueMilestoneItem> overdueList) {
}
