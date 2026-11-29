package com.company.pms.subproject.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.company.pms.subproject.domain.SubProject;
import java.util.List;
import org.apache.ibatis.annotations.Param;

public interface SubProjectMapper extends BaseMapper<SubProject> {

    /** 时间轴一次性取多个项目的子项目，按开始日期排序。 */
    List<SubProject> findForTimeline(@Param("projectIds") List<Long> projectIds,
                                     @Param("limit") int limit);
}
