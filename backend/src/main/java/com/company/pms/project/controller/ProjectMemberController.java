package com.company.pms.project.controller;

import com.company.pms.project.dto.AddMemberRequest;
import com.company.pms.project.dto.MemberDto;
import com.company.pms.project.dto.UpdateMemberRequest;
import com.company.pms.project.service.ProjectService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/members")
@RequiredArgsConstructor
public class ProjectMemberController {

    private final ProjectService projectService;

    @GetMapping
    public List<MemberDto> list(@PathVariable Long projectId) {
        return projectService.listMembers(projectId);
    }

    @PostMapping
    public List<MemberDto> add(@PathVariable Long projectId,
                              @Valid @RequestBody AddMemberRequest request) {
        return projectService.addMember(projectId, request);
    }

    @PatchMapping("/{userId}")
    public List<MemberDto> update(@PathVariable Long projectId, @PathVariable Long userId,
                                 @Valid @RequestBody UpdateMemberRequest request) {
        return projectService.updateMember(projectId, userId, request);
    }

    @DeleteMapping("/{userId}")
    public List<MemberDto> remove(@PathVariable Long projectId, @PathVariable Long userId) {
        return projectService.removeMember(projectId, userId);
    }
}
