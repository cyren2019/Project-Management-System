package com.company.pms.template.controller;

import com.company.pms.security.SecurityUtils;
import com.company.pms.template.dto.TemplateDto;
import com.company.pms.template.dto.TemplateRequest;
import com.company.pms.template.dto.TemplateSummaryDto;
import com.company.pms.template.service.TemplateService;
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
public class TemplateController {

    private final TemplateService templateService;

    @GetMapping("/api/templates")
    public List<TemplateDto> published() {
        return templateService.publishedList();
    }

    @GetMapping("/api/admin/templates")
    public List<TemplateSummaryDto> adminList() {
        return templateService.adminList();
    }

    @GetMapping("/api/admin/templates/{id}")
    public TemplateDto get(@PathVariable Long id) {
        return templateService.get(id);
    }

    @PostMapping("/api/admin/templates")
    public TemplateDto create(@Valid @RequestBody TemplateRequest request) {
        return templateService.create(request, SecurityUtils.currentUserId());
    }

    @PutMapping("/api/admin/templates/{id}")
    public TemplateDto update(@PathVariable Long id, @Valid @RequestBody TemplateRequest request) {
        return templateService.update(id, request);
    }

    @PostMapping("/api/admin/templates/{id}/clone")
    public TemplateDto clone(@PathVariable Long id) {
        return templateService.clone(id, SecurityUtils.currentUserId());
    }

    @PostMapping("/api/admin/templates/{id}/publish")
    public TemplateDto publish(@PathVariable Long id) {
        return templateService.publish(id);
    }

    @DeleteMapping("/api/admin/templates/{id}")
    public void delete(@PathVariable Long id) {
        templateService.delete(id);
    }
}
