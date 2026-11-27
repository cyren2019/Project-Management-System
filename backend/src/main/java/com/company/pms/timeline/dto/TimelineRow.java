package com.company.pms.timeline.dto;

import java.util.List;

public record TimelineRow(TimelineProjectDto project, List<TimelineMilestoneDto> milestones) {
}
