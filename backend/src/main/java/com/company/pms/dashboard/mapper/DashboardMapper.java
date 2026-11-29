package com.company.pms.dashboard.mapper;

import com.company.pms.dashboard.dto.DashboardActivityRow;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.project.domain.Project;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;

public interface DashboardMapper {

    List<Map<String, Object>> statusCountRows(@Param("admin") boolean admin,
                                              @Param("userId") Long userId);

    Long countActiveProjects(@Param("admin") boolean admin, @Param("userId") Long userId);

    Long countOverdueMilestones(@Param("today") LocalDate today,
                                @Param("admin") boolean admin,
                                @Param("userId") Long userId);

    Long countDueMilestones(@Param("from") LocalDate from,
                            @Param("to") LocalDate to,
                            @Param("admin") boolean admin,
                            @Param("userId") Long userId);

    List<Project> progressProjects(@Param("admin") boolean admin,
                                   @Param("userId") Long userId,
                                   @Param("limit") int limit);

    List<Milestone> overdueMilestones(@Param("today") LocalDate today,
                                      @Param("admin") boolean admin,
                                      @Param("userId") Long userId,
                                      @Param("limit") int limit);

    List<DashboardActivityRow> recentActivities(@Param("actions") List<String> actions,
                                                @Param("admin") boolean admin,
                                                @Param("userId") Long userId,
                                                @Param("limit") int limit);
}
