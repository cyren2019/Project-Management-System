package com.company.pms.dictionary.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.DictCategory;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.dictionary.domain.DictItem;
import com.company.pms.dictionary.dto.DictItemDto;
import com.company.pms.dictionary.dto.DictItemRequest;
import com.company.pms.dictionary.mapper.DictItemMapper;
import com.company.pms.milestone.mapper.MilestoneMapper;
import com.company.pms.project.mapper.ProjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DictionaryService {

    private final DictItemMapper dictItemMapper;
    private final ProjectMapper projectMapper;
    private final MilestoneMapper milestoneMapper;
    private final AuditService auditService;

    public Map<String, List<DictItemDto>> listEnabled() {
        Map<String, List<DictItemDto>> result = new LinkedHashMap<>();
        for (DictCategory category : DictCategory.values()) {
            result.put(category.name(), listByCategory(category, true).stream()
                    .map(DictItemDto::from).toList());
        }
        return result;
    }

    public List<DictItem> listByCategory(DictCategory category, boolean onlyEnabled) {
        LambdaQueryWrapper<DictItem> query = new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getCategory, category.name());
        if (onlyEnabled) {
            query.eq(DictItem::getEnabled, true);
        }
        query.orderByAsc(DictItem::getSortOrder).orderByAsc(DictItem::getCode);
        return dictItemMapper.selectList(query);
    }

    public List<DictItemDto> adminList(DictCategory category) {
        return dictItemMapper.selectList(new LambdaQueryWrapper<DictItem>()
                        .eq(category != null, DictItem::getCategory, category == null ? null : category.name())
                        .orderByAsc(DictItem::getCategory)
                        .orderByAsc(DictItem::getSortOrder))
                .stream().map(DictItemDto::from).toList();
    }

    public DictItem findByCode(DictCategory category, String code) {
        return dictItemMapper.selectOne(new LambdaQueryWrapper<DictItem>()
                .eq(DictItem::getCategory, category.name())
                .eq(DictItem::getCode, code));
    }

    public String labelOf(DictCategory category, String code) {
        DictItem item = findByCode(category, code);
        return item == null ? code : item.getLabel();
    }

    public DictItemDto requireEnabled(DictCategory category, String code) {
        DictItem item = findByCode(category, code);
        if (item == null || !Boolean.TRUE.equals(item.getEnabled())) {
            throw BizException.badRequest("字典项不存在或已停用: " + code);
        }
        return DictItemDto.from(item);
    }

    @Transactional
    public DictItemDto create(DictItemRequest request) {
        DictItem existing = findByCode(request.category(), request.code());
        if (existing != null) {
            throw BizException.conflict(ErrorCodes.DUPLICATE, "同分类下编码已存在");
        }
        DictItem item = new DictItem();
        apply(item, request);
        dictItemMapper.insert(item);
        auditService.record(LogCategory.SYSTEM.name(), "DICTIONARY_CREATED",
                AuditService.DICTIONARY, item.getId(), null,
                Map.of("category", item.getCategory(), "code", item.getCode(),
                        "label", item.getLabel()));
        return DictItemDto.from(dictItemMapper.selectById(item.getId()));
    }

    @Transactional
    public DictItemDto update(Long id, DictItemRequest request) {
        DictItem item = dictItemMapper.selectById(id);
        if (item == null) {
            throw BizException.notFound("字典项不存在");
        }
        DictItem sameCode = findByCode(request.category(), request.code());
        if (sameCode != null && !sameCode.getId().equals(id)) {
            throw BizException.conflict(ErrorCodes.DUPLICATE, "同分类下编码已存在");
        }
        Map<String, Object> before = Map.of(
                "code", item.getCode() == null ? "" : item.getCode(),
                "label", item.getLabel() == null ? "" : item.getLabel(),
                "enabled", Boolean.TRUE.equals(item.getEnabled()));
        apply(item, request);
        dictItemMapper.updateById(item);
        auditService.record(LogCategory.SYSTEM.name(), "DICTIONARY_UPDATED",
                AuditService.DICTIONARY, id, before,
                Map.of("code", item.getCode(), "label", item.getLabel(),
                        "enabled", Boolean.TRUE.equals(item.getEnabled())));
        return DictItemDto.from(dictItemMapper.selectById(id));
    }

    @Transactional
    public void delete(Long id) {
        DictItem item = dictItemMapper.selectById(id);
        if (item == null) {
            throw BizException.notFound("字典项不存在");
        }
        DictCategory category = DictCategory.valueOf(item.getCategory());
        long usage = category == DictCategory.PROJECT_TYPE
                ? projectMapper.countByTypeCode(item.getCode())
                : milestoneMapper.countByTypeCode(item.getCode());
        if (usage > 0) {
            String type = category == DictCategory.PROJECT_TYPE ? "项目类型" : "节点类型";
            String target = category == DictCategory.PROJECT_TYPE ? "个项目" : "个节点";
            throw BizException.conflict(ErrorCodes.CONFLICT,
                    "该" + type + "已被 " + usage + " " + target + "使用，无法删除；可先停用");
        }
        dictItemMapper.deleteById(id);
        auditService.record(LogCategory.SYSTEM.name(), "DICTIONARY_DELETED",
                AuditService.DICTIONARY, id,
                Map.of("category", item.getCategory(), "code", item.getCode(),
                        "label", item.getLabel()), null);
    }

    private void apply(DictItem item, DictItemRequest request) {
        item.setCategory(request.category().name());
        item.setCode(request.code().trim());
        item.setLabel(request.label().trim());
        item.setColor(request.color());
        item.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        item.setEnabled(request.enabled() == null || request.enabled());
    }
}
