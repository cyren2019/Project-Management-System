package com.company.pms.timeline.dto;

import java.util.List;

public record TimelineResponse(
        TimelineRange range,
        List<TimelineRow> rows,
        int totalProjects,
        int totalMilestones,
        boolean truncated) {
}
