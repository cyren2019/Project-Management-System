package com.company.pms.project.controller;

import com.company.pms.project.dto.ProjectActivityDto;
import com.company.pms.project.service.ProjectActivityService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ProjectActivityController {

    private final ProjectActivityService activityService;

    @GetMapping("/api/projects/{projectId}/activities")
    public List<ProjectActivityDto> list(@PathVariable Long projectId,
                                         @RequestParam(defaultValue = "50") int limit) {
        return activityService.listForProject(projectId, limit);
    }
}
