package com.company.pms.timeline.service;

import com.company.pms.common.BizException;
import com.company.pms.common.dto.DictRef;
import com.company.pms.common.dto.UserRef;
import com.company.pms.common.enums.DictCategory;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.dictionary.domain.DictItem;
import com.company.pms.dictionary.service.DictionaryService;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.milestone.mapper.MilestoneMapper;
import com.company.pms.project.domain.Project;
import com.company.pms.project.mapper.ProjectMapper;
import com.company.pms.security.SecurityUtils;
import com.company.pms.timeline.dto.TimelineMilestoneDto;
import com.company.pms.timeline.dto.TimelineProjectDto;
import com.company.pms.timeline.dto.TimelineRange;
import com.company.pms.timeline.dto.TimelineResponse;
import com.company.pms.timeline.dto.TimelineRow;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class TimelineService {

    private static final int MAX_PROJECTS = 200;
    private static final int MAX_MILESTONES = 2000;
    private static final int MAX_RANGE_DAYS = 1100;

    private final ProjectMapper projectMapper;
    private final MilestoneMapper milestoneMapper;
    private final DictionaryService dictionaryService;
    private final UserMapper userMapper;
    private final Clock clock;

    public TimelineResponse timeline(LocalDate from, LocalDate to, String keyword, String typeCode,
                                     String status, LocalDate filterFrom, LocalDate filterTo) {
        if (from == null || to == null) {
            throw BizException.badRequest("时间轴起止日期不能为空");
        }
        if (to.isBefore(from)) {
            throw BizException.badRequest("时间轴结束日期不能早于开始日期");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw BizException.badRequest("时间轴最长支持 " + MAX_RANGE_DAYS + " 天，请缩小视野");
        }
        var user = SecurityUtils.currentUser();
        List<Project> projects = projectMapper.findForTimeline(from, to, trimToNull(keyword),
                trimToNull(typeCode), trimToNull(status), filterFrom, filterTo,
                user.isGlobalAdmin(), user.getId(), MAX_PROJECTS + 1);
        boolean truncatedProjects = projects.size() > MAX_PROJECTS;
        if (truncatedProjects) {
            projects = projects.subList(0, MAX_PROJECTS);
        }
        if (projects.isEmpty()) {
            return new TimelineResponse(new TimelineRange(from, to), List.of(), 0, 0, false);
        }

        Map<String, DictItem> projectTypes = dictionaryService
                .listByCategory(DictCategory.PROJECT_TYPE, false).stream()
                .collect(Collectors.toMap(DictItem::getCode, Function.identity(), (a, b) -> a));
        Map<String, DictItem> milestoneTypes = dictionaryService
                .listByCategory(DictCategory.MILESTONE_TYPE, false).stream()
                .collect(Collectors.toMap(DictItem::getCode, Function.identity(), (a, b) -> a));

        List<Long> projectIds = projects.stream().map(Project::getId).toList();
        List<Milestone> milestones = milestoneMapper.findForTimeline(projectIds, from, to,
                MAX_MILESTONES + 1);
        boolean truncatedMilestones = milestones.size() > MAX_MILESTONES;
        if (truncatedMilestones) {
            milestones = milestones.subList(0, MAX_MILESTONES);
        }
        Map<Long, List<Milestone>> byProject = milestones.stream()
                .collect(Collectors.groupingBy(Milestone::getProjectId));

        Set<Long> userIds = new HashSet<>();
        projects.forEach(p -> {
            if (p.getOwnerId() != null) {
                userIds.add(p.getOwnerId());
            }
        });
        milestones.forEach(m -> {
            if (m.getOwnerId() != null) {
                userIds.add(m.getOwnerId());
            }
        });
        Map<Long, User> users = userIds.isEmpty() ? new HashMap<>()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));

        LocalDate today = LocalDate.now(clock);
        List<TimelineRow> rows = new ArrayList<>();
        for (Project project : projects) {
            DictItem type = projectTypes.get(project.getTypeCode());
            boolean overdue = ProjectStatus.IN_PROGRESS.name().equals(project.getStatus())
                    && project.getPlannedEndDate() != null
                    && project.getPlannedEndDate().isBefore(today);
            User owner = users.get(project.getOwnerId());
            TimelineProjectDto projectDto = new TimelineProjectDto(
                    project.getId(), project.getName(),
                    type == null ? new DictRef(project.getTypeCode(), project.getTypeCode(), "#6b7280")
                            : new DictRef(type.getCode(), type.getLabel(), type.getColor()),
                    project.getStatus(), project.getVisibility(),
                    owner == null ? null : new UserRef(owner.getId(), owner.getDisplayName()),
                    project.getStartDate(), project.getPlannedEndDate(), project.getActualEndDate(),
                    project.getProgress(), overdue);

            List<TimelineMilestoneDto> milestoneDtos = byProject
                    .getOrDefault(project.getId(), List.of()).stream()
                    .map(m -> {
                        DictItem mType = milestoneTypes.get(m.getTypeCode());
                        User mOwner = users.get(m.getOwnerId());
                        return new TimelineMilestoneDto(m.getId(), m.getName(),
                                mType == null ? new DictRef(m.getTypeCode(), m.getTypeCode(), "#6b7280")
                                        : new DictRef(mType.getCode(), mType.getLabel(), mType.getColor()),
                                m.getPlannedDate(), m.getImportance(), m.getStatus(),
                                m.getCompletedDate(),
                                mOwner == null ? null : new UserRef(mOwner.getId(), mOwner.getDisplayName()));
                    }).toList();
            rows.add(new TimelineRow(projectDto, milestoneDtos));
        }

        return new TimelineResponse(new TimelineRange(from, to), rows, rows.size(),
                milestones.size(), truncatedProjects || truncatedMilestones);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
