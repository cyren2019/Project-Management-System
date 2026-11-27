package com.company.pms.milestone.dto;

public record MilestonePermissions(
        boolean canEdit,
        boolean canDelete,
        boolean canReport,
        boolean canUpload,
        boolean canMarkDone) {
}
