package com.company.pms.subproject.controller;

import com.company.pms.subproject.dto.CreateSubProjectRequest;
import com.company.pms.subproject.dto.SubProjectDto;
import com.company.pms.subproject.dto.UpdateSubProjectRequest;
import com.company.pms.subproject.service.SubProjectService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SubProjectController {

    private final SubProjectService subProjectService;

    @GetMapping("/api/projects/{projectId}/sub-projects")
    public List<SubProjectDto> list(@PathVariable Long projectId) {
        return subProjectService.listByProject(projectId);
    }

    @PostMapping("/api/projects/{projectId}/sub-projects")
    public SubProjectDto create(@PathVariable Long projectId,
                                @Valid @RequestBody CreateSubProjectRequest request) {
        return subProjectService.create(projectId, request);
    }

    @PutMapping("/api/sub-projects/{id}")
    public SubProjectDto update(@PathVariable Long id,
                                @Valid @RequestBody UpdateSubProjectRequest request) {
        return subProjectService.update(id, request);
    }

    @DeleteMapping("/api/sub-projects/{id}")
    public void delete(@PathVariable Long id) {
        subProjectService.delete(id);
    }
}
