package com.company.pms.project.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.pms.project.domain.Project;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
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

    /** 生成下一个可读项目编号，如 PMS-2026-000123。 */
    @Select("""
            SELECT 'PMS-' || to_char(now(), 'YYYY') || '-'
                   || lpad(nextval('project_code_seq')::text, 6, '0')
            """)
    String nextCode();

    /** 统计未归档的同名项目数量（忽略大小写由 SQL 处理）。 */
    long countActiveByName(@Param("name") String name, @Param("excludeId") Long excludeId);

    /** 字典项删除前检查：使用该类型编码的项目数。 */
    @Select("SELECT COUNT(*) FROM projects WHERE type_code = #{typeCode}")
    long countByTypeCode(@Param("typeCode") String typeCode);

    /** 模板删除前检查：使用该模板的项目数。 */
    @Select("SELECT COUNT(*) FROM projects WHERE template_id = #{templateId}")
    long countByTemplateId(@Param("templateId") Long templateId);

    /** 事务级咨询锁：把同名项目的创建/改名串行化，避免并发穿透查重。 */
    @Select("""
            SELECT 1
            FROM (SELECT pg_advisory_xact_lock(hashtextextended(#{name}, 0))) AS locked
            """)
    int lockActiveName(@Param("name") String name);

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
