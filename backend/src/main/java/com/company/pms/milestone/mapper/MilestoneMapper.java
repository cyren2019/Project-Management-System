package com.company.pms.milestone.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.milestone.domain.MilestoneStats;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface MilestoneMapper extends BaseMapper<Milestone> {

    @Select("""
            SELECT count(*) FILTER (WHERE status <> 'CANCELED') AS total,
                   count(*) FILTER (WHERE status = 'DONE') AS done
            FROM milestones
            WHERE project_id = #{projectId}
              AND deleted_at IS NULL
            """)
    MilestoneStats statsForProject(@Param("projectId") Long projectId);

    /** 字典项删除前检查：使用该类型编码的节点数（含软删除，避免回收站数据失去类型）。 */
    @Select("SELECT COUNT(*) FROM milestones WHERE type_code = #{typeCode}")
    long countByTypeCode(@Param("typeCode") String typeCode);

    @Select("""
            SELECT m.* FROM milestones m
            JOIN projects p ON p.id = m.project_id
            WHERE m.status = 'PENDING'
              AND m.planned_date BETWEEN #{from} AND #{to}
              AND m.deleted_at IS NULL
              AND p.status NOT IN ('ARCHIVED', 'COMPLETED', 'TERMINATED')
            """)
    List<Milestone> findDueSoon(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Select("""
            SELECT m.* FROM milestones m
            JOIN projects p ON p.id = m.project_id
            WHERE m.status = 'PENDING'
              AND m.planned_date < #{today}
              AND m.deleted_at IS NULL
              AND p.status NOT IN ('ARCHIVED', 'COMPLETED', 'TERMINATED')
            """)
    List<Milestone> findOverdue(@Param("today") LocalDate today);

    List<Milestone> findForTimeline(@Param("projectIds") List<Long> projectIds,
                                    @Param("from") LocalDate from,
                                    @Param("to") LocalDate to,
                                    @Param("limit") int limit);
}
