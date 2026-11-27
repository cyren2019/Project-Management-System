package com.company.pms.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.pms.project.domain.Project;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface ProjectMapper extends BaseMapper<Project> {

    Page<Project> searchProjects(Page<Project> page,
                                 @Param("keyword") String keyword,
                                 @Param("typeCode") String typeCode,
                                 @Param("status") String status,
                                 @Param("filterFrom") LocalDate filterFrom,
                                 @Param("filterTo") LocalDate filterTo,
                                 @Param("includeArchived") boolean includeArchived,
                                 @Param("admin") boolean admin,
                                 @Param("userId") Long userId);

    List<Project> findForTimeline(@Param("from") LocalDate from,
                                  @Param("to") LocalDate to,
                                  @Param("keyword") String keyword,
                                  @Param("typeCode") String typeCode,
                                  @Param("status") String status,
                                  @Param("filterFrom") LocalDate filterFrom,
                                  @Param("filterTo") LocalDate filterTo,
                                  @Param("admin") boolean admin,
                                  @Param("userId") Long userId,
                                  @Param("limit") int limit);

    @Update("""
            UPDATE projects
            SET milestone_total = #{total},
                milestone_done = #{done},
                progress = #{progress}
            WHERE id = #{id}
            """)
    int updateProgress(@Param("id") Long id,
                       @Param("total") int total,
                       @Param("done") int done,
                       @Param("progress") int progress);
}
