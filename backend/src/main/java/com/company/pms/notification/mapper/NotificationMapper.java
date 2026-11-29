package com.company.pms.notification.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.company.pms.notification.domain.Notification;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

public interface NotificationMapper extends BaseMapper<Notification> {

    @Insert("""
            INSERT INTO notifications
                (user_id, type, title, body, project_id, milestone_id, transfer_request_id,
                 link_url, dedupe_key)
            VALUES
                (#{userId}, #{type}, #{title}, #{body}, #{projectId}, #{milestoneId},
                 #{transferRequestId}, #{linkUrl}, #{dedupeKey})
            ON CONFLICT (dedupe_key) DO NOTHING
            """)
    int insertIgnore(@Param("userId") Long userId,
                     @Param("type") String type,
                     @Param("title") String title,
                     @Param("body") String body,
                     @Param("projectId") Long projectId,
                     @Param("milestoneId") Long milestoneId,
                     @Param("transferRequestId") Long transferRequestId,
                     @Param("linkUrl") String linkUrl,
                     @Param("dedupeKey") String dedupeKey);
}
