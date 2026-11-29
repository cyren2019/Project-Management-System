package com.company.pms.template.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.FieldType;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.common.enums.TemplateStatus;
import com.company.pms.common.enums.UserStatus;
import com.company.pms.template.domain.Template;
import com.company.pms.template.domain.TemplateField;
import com.company.pms.template.dto.TemplateDto;
import com.company.pms.template.dto.TemplateFieldDto;
import com.company.pms.template.dto.TemplateFieldRequest;
import com.company.pms.template.dto.TemplateRequest;
import com.company.pms.template.dto.TemplateSummaryDto;
import com.company.pms.project.mapper.ProjectMapper;
import com.company.pms.template.mapper.TemplateFieldMapper;
import com.company.pms.template.mapper.TemplateMapper;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class TemplateService {

    private final TemplateMapper templateMapper;
    private final TemplateFieldMapper templateFieldMapper;
    private final ProjectMapper projectMapper;
    private final UserMapper userMapper;
    private final AuditService auditService;

    public List<TemplateDto> publishedList() {
        List<Template> templates = templateMapper.selectList(new LambdaQueryWrapper<Template>()
                .eq(Template::getStatus, TemplateStatus.PUBLISHED.name())
                .orderByAsc(Template::getName)
                .orderByDesc(Template::getVersion));
        return templates.stream().map(this::toDto).toList();
    }

    public List<TemplateSummaryDto> adminList() {
        List<Template> templates = templateMapper.selectList(new LambdaQueryWrapper<Template>()
                .orderByAsc(Template::getName)
                .orderByDesc(Template::getVersion));
        return templates.stream()
                .map(t -> TemplateSummaryDto.from(t, (int) countFields(t.getId())))
                .toList();
    }

    public Template requireById(Long id) {
        Template template = templateMapper.selectById(id);
        if (template == null) {
            throw BizException.notFound("模板不存在");
        }
        return template;
    }

    public Template maybeById(Long id) {
        return id == null ? null : templateMapper.selectById(id);
    }

    public Template requirePublished(Long id) {
        Template template = requireById(id);
        if (!TemplateStatus.PUBLISHED.name().equals(template.getStatus())) {
            throw BizException.badRequest("只能引用已发布的模板");
        }
        return template;
    }

    public TemplateDto get(Long id) {
        return toDto(requireById(id));
    }

    public List<TemplateField> fieldsOf(Long templateId) {
        return templateFieldMapper.selectList(new LambdaQueryWrapper<TemplateField>()
                .eq(TemplateField::getTemplateId, templateId)
                .orderByAsc(TemplateField::getSortOrder)
                .orderByAsc(TemplateField::getId));
    }

    @Transactional
    public TemplateDto create(TemplateRequest request, Long userId) {
        Template template = new Template();
        template.setName(request.name().trim());
        template.setVersion(1);
        template.setStatus(TemplateStatus.DRAFT.name());
        template.setCreatedBy(userId);
        templateMapper.insert(template);
        replaceFields(template.getId(), request.fields());
        auditService.record(LogCategory.SYSTEM.name(), "TEMPLATE_CREATED",
                AuditService.TEMPLATE, template.getId(), null,
                Map.of("name", template.getName(), "version", template.getVersion()));
        return toDto(templateMapper.selectById(template.getId()));
    }

    @Transactional
    public TemplateDto update(Long id, TemplateRequest request) {
        Template template = requireById(id);
        if (!TemplateStatus.DRAFT.name().equals(template.getStatus())) {
            throw BizException.conflict(ErrorCodes.CONFLICT, "已发布模板不可修改，请克隆新版本");
        }
        template.setName(request.name().trim());
        templateMapper.updateById(template);
        if (request.fields() != null) {
            replaceFields(id, request.fields());
        }
        auditService.record(LogCategory.SYSTEM.name(), "TEMPLATE_UPDATED",
                AuditService.TEMPLATE, id, null,
                Map.of("name", template.getName(), "version", template.getVersion()));
        return toDto(templateMapper.selectById(id));
    }

    @Transactional
    public TemplateDto clone(Long id, Long userId) {
        Template source = requireById(id);
        int nextVersion = templateMapper.selectList(new LambdaQueryWrapper<Template>()
                        .eq(Template::getName, source.getName()))
                .stream().map(Template::getVersion).filter(v -> v != null)
                .max(Integer::compareTo).orElse(source.getVersion()) + 1;
        Template copy = new Template();
        copy.setName(source.getName());
        copy.setVersion(nextVersion);
        copy.setStatus(TemplateStatus.DRAFT.name());
        copy.setSourceTemplateId(source.getId());
        copy.setCreatedBy(userId);
        templateMapper.insert(copy);
        for (TemplateField field : fieldsOf(source.getId())) {
            TemplateField newField = new TemplateField();
            newField.setTemplateId(copy.getId());
            newField.setFieldKey(field.getFieldKey());
            newField.setLabel(field.getLabel());
            newField.setFieldType(field.getFieldType());
            newField.setRequired(field.getRequired());
            newField.setOptions(new ArrayList<>(field.getOptions() == null ? List.of() : field.getOptions()));
            newField.setHelpText(field.getHelpText());
            newField.setSortOrder(field.getSortOrder());
            templateFieldMapper.insert(newField);
        }
        auditService.record(LogCategory.SYSTEM.name(), "TEMPLATE_CLONED",
                AuditService.TEMPLATE, copy.getId(), null,
                Map.of("name", copy.getName(), "version", copy.getVersion(),
                        "sourceTemplateId", source.getId()));
        return toDto(templateMapper.selectById(copy.getId()));
    }

    @Transactional
    public TemplateDto publish(Long id) {
        Template template = requireById(id);
        if (!TemplateStatus.DRAFT.name().equals(template.getStatus())) {
            throw BizException.conflict(ErrorCodes.CONFLICT, "该模板已发布");
        }
        if (countFields(id) == 0) {
            throw BizException.badRequest("模板至少需要一个字段");
        }
        template.setStatus(TemplateStatus.PUBLISHED.name());
        template.setPublishedAt(OffsetDateTime.now());
        templateMapper.updateById(template);
        auditService.record(LogCategory.SYSTEM.name(), "TEMPLATE_PUBLISHED",
                AuditService.TEMPLATE, id, null,
                Map.of("name", template.getName(), "version", template.getVersion()));
        return toDto(templateMapper.selectById(id));
    }

    @Transactional
    public void delete(Long id) {
        Template template = requireById(id);
        long used = projectMapper.countByTemplateId(id);
        if (used > 0) {
            throw BizException.conflict(ErrorCodes.CONFLICT,
                    "该模板已被 " + used + " 个项目使用，无法删除");
        }
        // 克隆版本只保留来源关系用于追溯；删除源模板时断开引用即可，不阻止删除。
        templateMapper.clearSourceReferences(id);
        templateFieldMapper.delete(new LambdaQueryWrapper<TemplateField>()
                .eq(TemplateField::getTemplateId, id));
        templateMapper.deleteById(id);
        auditService.record(LogCategory.SYSTEM.name(), "TEMPLATE_DELETED",
                AuditService.TEMPLATE, id,
                Map.of("name", template.getName(), "version", template.getVersion()), null);
    }

    public Map<String, Object> validateAndNormalize(Long templateId, Map<String, Object> rawValues) {
        Map<String, Object> values = rawValues == null ? new LinkedHashMap<>() : new LinkedHashMap<>(rawValues);
        if (templateId == null) {
            if (!values.isEmpty()) {
                throw BizException.badRequest("未选择模板时不能填写自定义字段");
            }
            return values;
        }
        Template template = requirePublished(templateId);
        List<TemplateField> fields = fieldsOf(template.getId());
        Map<String, String> errors = new LinkedHashMap<>();
        for (TemplateField field : fields) {
            Object raw = values.get(field.getFieldKey());
            if (isBlank(raw)) {
                if (Boolean.TRUE.equals(field.getRequired())) {
                    errors.put(field.getFieldKey(), field.getLabel() + " 为必填项");
                }
                continue;
            }
            Object normalized = normalize(field, raw, errors);
            if (normalized != null) {
                values.put(field.getFieldKey(), normalized);
            }
        }
        if (!errors.isEmpty()) {
            throw new BizException(org.springframework.http.HttpStatus.BAD_REQUEST,
                    ErrorCodes.VALIDATION_FAILED, "自定义字段校验失败", errors);
        }
        return values;
    }

    public String customValuesSearchText(Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        return values.values().stream()
                .filter(v -> v != null)
                .map(Object::toString)
                .collect(Collectors.joining(" "));
    }

    private Object normalize(TemplateField field, Object raw, Map<String, String> errors) {
        FieldType type = FieldType.valueOf(field.getFieldType());
        List<String> options = field.getOptions() == null ? List.of() : field.getOptions();
        return switch (type) {
            case TEXT, TEXTAREA -> {
                String text = raw.toString().trim();
                if (text.length() > 5000) {
                    errors.put(field.getFieldKey(), field.getLabel() + " 不能超过 5000 字");
                    yield null;
                }
                yield text;
            }
            case NUMBER -> {
                try {
                    yield new BigDecimal(raw.toString().trim());
                } catch (NumberFormatException e) {
                    errors.put(field.getFieldKey(), field.getLabel() + " 必须为数字");
                    yield null;
                }
            }
            case DATE -> {
                try {
                    yield LocalDate.parse(raw.toString().trim()).toString();
                } catch (DateTimeParseException e) {
                    errors.put(field.getFieldKey(), field.getLabel() + " 必须为 YYYY-MM-DD 日期");
                    yield null;
                }
            }
            case SELECT -> {
                String value = raw.toString();
                if (!options.contains(value)) {
                    errors.put(field.getFieldKey(), field.getLabel() + " 的值不在可选项中");
                    yield null;
                }
                yield value;
            }
            case MULTI_SELECT -> {
                if (!(raw instanceof List<?> list)) {
                    errors.put(field.getFieldKey(), field.getLabel() + " 必须为多选列表");
                    yield null;
                }
                List<String> selected = new ArrayList<>();
                for (Object item : list) {
                    String value = item == null ? "" : item.toString();
                    if (!options.contains(value)) {
                        errors.put(field.getFieldKey(), field.getLabel() + " 含无效选项: " + value);
                        yield null;
                    }
                    selected.add(value);
                }
                yield selected;
            }
            case USER -> {
                try {
                    long userId = Long.parseLong(raw.toString().trim());
                    User user = userMapper.selectById(userId);
                    if (user == null || !UserStatus.ACTIVE.name().equals(user.getStatus())) {
                        errors.put(field.getFieldKey(), field.getLabel() + " 指定的用户不存在或已禁用");
                        yield null;
                    }
                    yield userId;
                } catch (NumberFormatException e) {
                    errors.put(field.getFieldKey(), field.getLabel() + " 必须为用户 ID");
                    yield null;
                }
            }
        };
    }

    private void replaceFields(Long templateId, List<TemplateFieldRequest> fields) {
        if (fields == null) {
            return;
        }
        Set<String> keys = new HashSet<>();
        for (TemplateFieldRequest field : fields) {
            if (!keys.add(field.fieldKey())) {
                throw BizException.badRequest("字段键重复: " + field.fieldKey());
            }
            if ((field.fieldType() == FieldType.SELECT || field.fieldType() == FieldType.MULTI_SELECT)
                    && (field.options() == null || field.options().isEmpty())) {
                throw BizException.badRequest("选择类字段必须配置选项: " + field.label());
            }
        }
        templateFieldMapper.delete(new LambdaQueryWrapper<TemplateField>()
                .eq(TemplateField::getTemplateId, templateId));
        int index = 0;
        for (TemplateFieldRequest request : fields) {
            TemplateField field = new TemplateField();
            field.setTemplateId(templateId);
            field.setFieldKey(request.fieldKey());
            field.setLabel(request.label().trim());
            field.setFieldType(request.fieldType().name());
            field.setRequired(Boolean.TRUE.equals(request.required()));
            field.setOptions(request.options() == null ? new ArrayList<>()
                    : request.options().stream().filter(StringUtils::hasText).map(String::trim).distinct().toList());
            field.setHelpText(request.helpText());
            field.setSortOrder(request.sortOrder() == null ? index : request.sortOrder());
            templateFieldMapper.insert(field);
            index++;
        }
    }

    private long countFields(Long templateId) {
        return templateFieldMapper.selectCount(new LambdaQueryWrapper<TemplateField>()
                .eq(TemplateField::getTemplateId, templateId));
    }

    private TemplateDto toDto(Template template) {
        List<TemplateFieldDto> fields = fieldsOf(template.getId()).stream()
                .map(TemplateFieldDto::from).toList();
        return TemplateDto.from(template, fields);
    }

    private boolean isBlank(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof CharSequence sequence) {
            return sequence.toString().isBlank();
        }
        if (value instanceof List<?> list) {
            return list.isEmpty();
        }
        return false;
    }
}
