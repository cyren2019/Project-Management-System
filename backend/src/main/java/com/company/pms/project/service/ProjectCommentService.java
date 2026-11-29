package com.company.pms.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.common.BizException;
import com.company.pms.common.dto.UserRef;
import com.company.pms.project.domain.Project;
import com.company.pms.project.domain.ProjectComment;
import com.company.pms.project.dto.CreateCommentRequest;
import com.company.pms.project.dto.ProjectCommentDto;
import com.company.pms.project.mapper.ProjectCommentMapper;
import com.company.pms.security.ProjectAccessService;
import com.company.pms.security.SecurityUtils;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 项目留言：可读用户可留言，作者与项目管理者可删除。 */
@Service
@RequiredArgsConstructor
public class ProjectCommentService {

    private static final int MAX_COMMENTS = 200;

    private final ProjectCommentMapper commentMapper;
    private final UserMapper userMapper;
    private final ProjectAccessService accessService;

    public List<ProjectCommentDto> list(Long projectId) {
        accessService.requireReadable(projectId);
        List<ProjectComment> rows = commentMapper.selectList(new LambdaQueryWrapper<ProjectComment>()
                .eq(ProjectComment::getProjectId, projectId)
                .orderByDesc(ProjectComment::getCreatedAt)
                .orderByDesc(ProjectComment::getId)
                .last("LIMIT " + MAX_COMMENTS));
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = rows.stream().map(ProjectComment::getUserId).collect(Collectors.toSet());
        Map<Long, User> users = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        List<ProjectCommentDto> ordered = new ArrayList<>(rows.stream()
                .map(row -> toDto(row, users.get(row.getUserId())))
                .toList());
        // 列表按时间正序展示（最新在底部），查询时倒序取最近 200 条。
        java.util.Collections.reverse(ordered);
        return ordered;
    }

    @Transactional
    public ProjectCommentDto create(Long projectId, CreateCommentRequest request) {
        accessService.requireReadable(projectId);
        Long userId = SecurityUtils.currentUserId();
        ProjectComment comment = new ProjectComment();
        comment.setProjectId(projectId);
        comment.setUserId(userId);
        comment.setContent(request.content().trim());
        commentMapper.insert(comment);
        return toDto(commentMapper.selectById(comment.getId()), userMapper.selectById(userId));
    }

    @Transactional
    public void delete(Long projectId, Long commentId) {
        Project project = accessService.requireReadable(projectId);
        ProjectComment comment = commentMapper.selectById(commentId);
        if (comment == null || !Objects.equals(comment.getProjectId(), projectId)) {
            throw BizException.notFound("留言不存在");
        }
        boolean author = Objects.equals(comment.getUserId(), SecurityUtils.currentUserId());
        if (!author && !accessService.canManage(project)) {
            throw BizException.forbidden("无权删除该留言");
        }
        commentMapper.deleteById(commentId);
    }

    private ProjectCommentDto toDto(ProjectComment comment, User user) {
        UserRef ref = user == null
                ? new UserRef(comment.getUserId(), "已删除用户")
                : new UserRef(user.getId(), user.getDisplayName());
        return new ProjectCommentDto(comment.getId(), ref, comment.getContent(),
                comment.getCreatedAt());
    }
}
