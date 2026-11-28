package com.company.pms.project.controller;

import com.company.pms.project.dto.ProjectFolderDto;
import com.company.pms.project.service.ProjectFolderService;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/folders")
@RequiredArgsConstructor
public class ProjectFolderController {

    private final ProjectFolderService folderService;

    @GetMapping
    public List<ProjectFolderDto> list() {
        return folderService.list();
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('SYS_ADMIN')")
    public ProjectFolderDto rename(@PathVariable Long id, @RequestBody RenameFolderRequest request) {
        return folderService.rename(id, request.name());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SYS_ADMIN')")
    public void delete(@PathVariable Long id) {
        folderService.delete(id);
    }

    public record RenameFolderRequest(@NotBlank String name) {
    }
}
