package com.company.pms.project.controller;

import com.company.pms.common.PageResult;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.dto.ProjectListItemDto;
import com.company.pms.project.dto.ProjectQuery;
import com.company.pms.project.dto.ProjectStatusRequest;
import com.company.pms.project.dto.TransferOwnerRequest;
import com.company.pms.project.dto.UpdateProjectRequest;
import com.company.pms.project.dto.VersionRequest;
import com.company.pms.project.service.ProjectService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @GetMapping
    public PageResult<ProjectListItemDto> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate filterFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate filterTo,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "50") long size,
            @RequestParam(defaultValue = "false") boolean includeArchived) {
        return projectService.list(new ProjectQuery(keyword, type, status, filterFrom, filterTo,
                page, size, includeArchived));
    }

    @PostMapping
    public ProjectDetailDto create(@Valid @RequestBody CreateProjectRequest request) {
        return projectService.create(request);
    }

    @GetMapping("/{id}")
    public ProjectDetailDto detail(@PathVariable Long id) {
        return projectService.detail(id);
    }

    @PutMapping("/{id}")
    public ProjectDetailDto update(@PathVariable Long id, @Valid @RequestBody UpdateProjectRequest request) {
        return projectService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public ProjectDetailDto patchStatus(@PathVariable Long id,
                                        @Valid @RequestBody ProjectStatusRequest request) {
        return projectService.patchStatus(id, request);
    }

    @PostMapping("/{id}/archive")
    public ProjectDetailDto archive(@PathVariable Long id,
                                    @RequestBody(required = false) VersionRequest request) {
        return projectService.archive(id, request == null ? null : request.version());
    }

    @PostMapping("/{id}/transfer-owner")
    public ProjectDetailDto transferOwner(@PathVariable Long id,
                                          @Valid @RequestBody TransferOwnerRequest request) {
        return projectService.transferOwner(id, request);
    }
}
