package com.company.pms.milestone.controller;

import com.company.pms.milestone.dto.CreateMilestoneRequest;
import com.company.pms.milestone.dto.MilestoneDetailDto;
import com.company.pms.milestone.dto.MilestoneDto;
import com.company.pms.milestone.dto.MilestoneStatusRequest;
import com.company.pms.milestone.dto.UpdateMilestoneRequest;
import com.company.pms.milestone.service.MilestoneService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MilestoneController {

    private final MilestoneService milestoneService;

    @GetMapping("/api/projects/{projectId}/milestones")
    public List<MilestoneDto> list(@PathVariable Long projectId) {
        return milestoneService.listByProject(projectId);
    }

    @PostMapping("/api/projects/{projectId}/milestones")
    public MilestoneDetailDto create(@PathVariable Long projectId,
                                     @Valid @RequestBody CreateMilestoneRequest request) {
        return milestoneService.create(projectId, request);
    }

    @GetMapping("/api/milestones/{id}")
    public MilestoneDetailDto detail(@PathVariable Long id) {
        return milestoneService.detail(id);
    }

    @PutMapping("/api/milestones/{id}")
    public MilestoneDetailDto update(@PathVariable Long id,
                                     @Valid @RequestBody UpdateMilestoneRequest request) {
        return milestoneService.update(id, request);
    }

    @PatchMapping("/api/milestones/{id}/status")
    public MilestoneDetailDto patchStatus(@PathVariable Long id,
                                          @Valid @RequestBody MilestoneStatusRequest request) {
        return milestoneService.patchStatus(id, request);
    }

    @DeleteMapping("/api/milestones/{id}")
    public void delete(@PathVariable Long id) {
        milestoneService.delete(id);
    }

    /** 回收站：列出该项目已软删除的节点，仅项目管理者可见。 */
    @GetMapping("/api/projects/{projectId}/recycle")
    public List<MilestoneDto> recycle(@PathVariable Long projectId) {
        return milestoneService.listDeleted(projectId);
    }

    /** 从回收站恢复节点及其附件。 */
    @PostMapping("/api/milestones/{id}/restore")
    public MilestoneDetailDto restore(@PathVariable Long id) {
        return milestoneService.restore(id);
    }
}
