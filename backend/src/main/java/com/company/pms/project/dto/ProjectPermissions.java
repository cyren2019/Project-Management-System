package com.company.pms.project.dto;

public record ProjectPermissions(
        boolean canEdit,
        boolean canManageMembers,
        boolean canArchive,
        boolean canTransferOwner,
        boolean canCreateMilestone,
        boolean canManageSubProjects) {
}
