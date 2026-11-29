package com.company.pms.project.controller;

import com.company.pms.project.dto.CreateCommentRequest;
import com.company.pms.project.dto.ProjectCommentDto;
import com.company.pms.project.service.ProjectCommentService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ProjectCommentController {

    private final ProjectCommentService commentService;

    @GetMapping("/api/projects/{projectId}/comments")
    public List<ProjectCommentDto> list(@PathVariable Long projectId) {
        return commentService.list(projectId);
    }

    @PostMapping("/api/projects/{projectId}/comments")
    public ProjectCommentDto create(@PathVariable Long projectId,
                                    @Valid @RequestBody CreateCommentRequest request) {
        return commentService.create(projectId, request);
    }

    @DeleteMapping("/api/projects/{projectId}/comments/{commentId}")
    public void delete(@PathVariable Long projectId, @PathVariable Long commentId) {
        commentService.delete(projectId, commentId);
    }
}
