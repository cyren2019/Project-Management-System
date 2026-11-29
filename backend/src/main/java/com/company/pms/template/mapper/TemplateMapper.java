package com.company.pms.template.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.company.pms.template.domain.Template;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface TemplateMapper extends BaseMapper<Template> {

    /** 删除源模板时断开克隆版本的来源引用，避免自引用外键阻止删除。 */
    @Update("UPDATE templates SET source_template_id = NULL WHERE source_template_id = #{id}")
    int clearSourceReferences(@Param("id") Long id);
}
