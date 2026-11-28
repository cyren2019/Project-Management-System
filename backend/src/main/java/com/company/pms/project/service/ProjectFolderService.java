package com.company.pms.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.common.BizException;
import com.company.pms.project.domain.ProjectFolder;
import com.company.pms.project.dto.ProjectFolderDto;
import com.company.pms.project.mapper.ProjectFolderMapper;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ProjectFolderService {

    private static final int MAX_NAME_LENGTH = 60;

    private final ProjectFolderMapper folderMapper;

    public List<ProjectFolderDto> list() {
        return folderMapper.selectList(new LambdaQueryWrapper<ProjectFolder>()
                        .orderByAsc(ProjectFolder::getSortOrder)
                        .orderByAsc(ProjectFolder::getName))
                .stream().map(this::toDto).toList();
    }

    /**
     * 按名称取目录，不存在则创建——项目表单里允许直接输入新目录名。
     * 返回 null 表示不归属任何目录（未分组）。
     */
    @Transactional
    public ProjectFolder resolveByName(String rawName) {
        if (!StringUtils.hasText(rawName)) {
            return null;
        }
        String name = rawName.trim();
        if (name.length() > MAX_NAME_LENGTH) {
            throw BizException.badRequest("目录名称不能超过 " + MAX_NAME_LENGTH + " 字");
        }
        ProjectFolder existing = findByName(name);
        if (existing != null) {
            return existing;
        }
        ProjectFolder folder = new ProjectFolder();
        folder.setName(name);
        folder.setSortOrder(0);
        folderMapper.insert(folder);
        return folder;
    }

    @Transactional
    public ProjectFolderDto rename(Long id, String rawName) {
        ProjectFolder folder = requireFolder(id);
        if (!StringUtils.hasText(rawName)) {
            throw BizException.badRequest("目录名称不能为空");
        }
        String name = rawName.trim();
        if (name.length() > MAX_NAME_LENGTH) {
            throw BizException.badRequest("目录名称不能超过 " + MAX_NAME_LENGTH + " 字");
        }
        ProjectFolder sameName = findByName(name);
        if (sameName != null && !sameName.getId().equals(id)) {
            throw BizException.conflict("DUPLICATE", "已存在同名目录");
        }
        folder.setName(name);
        folderMapper.updateById(folder);
        return toDto(folder);
    }

    @Transactional
    public void delete(Long id) {
        requireFolder(id);
        // projects.folder_id 外键为 ON DELETE SET NULL，删除后项目回到「未分组」
        folderMapper.deleteById(id);
    }

    private ProjectFolder findByName(String name) {
        return folderMapper.selectList(new LambdaQueryWrapper<ProjectFolder>())
                .stream()
                .filter(f -> f.getName().toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT)))
                .findFirst()
                .orElse(null);
    }

    private ProjectFolder requireFolder(Long id) {
        ProjectFolder folder = folderMapper.selectById(id);
        if (folder == null) {
            throw BizException.notFound("目录不存在");
        }
        return folder;
    }

    private ProjectFolderDto toDto(ProjectFolder folder) {
        return new ProjectFolderDto(folder.getId(), folder.getName(), folder.getSortOrder());
    }
}
