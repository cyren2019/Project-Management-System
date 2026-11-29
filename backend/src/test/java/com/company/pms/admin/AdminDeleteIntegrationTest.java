package com.company.pms.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.company.pms.IntegrationTestBase;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.DictCategory;
import com.company.pms.common.enums.FieldType;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.dictionary.domain.DictItem;
import com.company.pms.dictionary.dto.DictItemDto;
import com.company.pms.dictionary.dto.DictItemRequest;
import com.company.pms.dictionary.service.DictionaryService;
import com.company.pms.milestone.dto.CreateMilestoneRequest;
import com.company.pms.milestone.service.MilestoneService;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.service.ProjectService;
import com.company.pms.template.dto.TemplateDto;
import com.company.pms.template.dto.TemplateFieldRequest;
import com.company.pms.template.dto.TemplateRequest;
import com.company.pms.template.service.TemplateService;
import com.company.pms.user.domain.User;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class AdminDeleteIntegrationTest extends IntegrationTestBase {

    @Autowired
    private DictionaryService dictionaryService;

    @Autowired
    private TemplateService templateService;

    @Autowired
    private ProjectService projectService;

    @Autowired
    private MilestoneService milestoneService;

    private ProjectDetailDto createProject(User owner, String typeCode, Long templateId) {
        loginAs(owner);
        return projectService.create(new CreateProjectRequest(
                uniqueProjectName("删除测试"), null, typeCode, ProjectVisibility.PUBLIC,
                owner.getId(), LocalDate.now(), LocalDate.now().plusDays(30), templateId,
                null, null, null));
    }

    private TemplateDto createTemplate(User owner, String name, boolean withField) {
        loginAs(owner);
        List<TemplateFieldRequest> fields = withField
                ? List.of(new TemplateFieldRequest("field1", "字段1", FieldType.TEXT,
                        false, List.of(), null, 0))
                : List.of();
        return templateService.create(new TemplateRequest(name, fields), owner.getId());
    }

    @Test
    void unusedDictionaryItemCanBeDeleted() {
        User owner = newUser("owner");
        loginAs(owner);
        String code = "TMP_" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 8).toUpperCase(Locale.ROOT);
        DictItemDto created = dictionaryService.create(new DictItemRequest(
                DictCategory.PROJECT_TYPE, code, "临时项目类型", "#123456", 0, true));

        dictionaryService.delete(created.id());

        assertNull(dictionaryService.findByCode(DictCategory.PROJECT_TYPE, code));
    }

    @Test
    void projectTypeInUseCannotBeDeleted() {
        User owner = newUser("owner");
        createProject(owner, "AI", null);
        DictItem item = dictionaryService.findByCode(DictCategory.PROJECT_TYPE, "AI");

        BizException error = assertThrows(BizException.class,
                () -> dictionaryService.delete(item.getId()));

        assertEquals(ErrorCodes.CONFLICT, error.getCode());
    }

    @Test
    void milestoneTypeInUseCannotBeDeleted() {
        User owner = newUser("owner");
        ProjectDetailDto project = createProject(owner, "AI", null);
        loginAs(owner);
        milestoneService.create(project.id(), new CreateMilestoneRequest(
                "节点", "REPORT", LocalDate.now(), 3, owner.getId(), null, null, null));
        DictItem item = dictionaryService.findByCode(DictCategory.MILESTONE_TYPE, "REPORT");

        BizException error = assertThrows(BizException.class,
                () -> dictionaryService.delete(item.getId()));

        assertEquals(ErrorCodes.CONFLICT, error.getCode());
    }

    @Test
    void unusedTemplateCanBeDeleted() {
        User owner = newUser("owner");
        TemplateDto template = createTemplate(owner, uniqueProjectName("待删除模板"), false);

        templateService.delete(template.id());

        BizException error = assertThrows(BizException.class,
                () -> templateService.get(template.id()));
        assertEquals(ErrorCodes.NOT_FOUND, error.getCode());
    }

    @Test
    void publishedTemplateInUseCannotBeDeleted() {
        User owner = newUser("owner");
        TemplateDto template = createTemplate(owner, uniqueProjectName("使用中模板"), true);
        templateService.publish(template.id());
        createProject(owner, "AI", template.id());

        BizException error = assertThrows(BizException.class,
                () -> templateService.delete(template.id()));

        assertEquals(ErrorCodes.CONFLICT, error.getCode());
    }

    @Test
    void deletingSourceTemplateClearsCloneReference() {
        User owner = newUser("owner");
        TemplateDto source = createTemplate(owner, uniqueProjectName("源模板"), false);
        loginAs(owner);
        TemplateDto clone = templateService.clone(source.id(), owner.getId());

        templateService.delete(source.id());

        assertNull(templateService.get(clone.id()).sourceTemplateId());
    }
}
