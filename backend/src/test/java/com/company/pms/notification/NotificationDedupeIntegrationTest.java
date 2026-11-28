package com.company.pms.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.IntegrationTestBase;
import com.company.pms.common.enums.NotificationType;
import com.company.pms.notification.domain.Notification;
import com.company.pms.notification.mapper.NotificationMapper;
import com.company.pms.notification.service.NotificationService;
import com.company.pms.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class NotificationDedupeIntegrationTest extends IntegrationTestBase {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationMapper notificationMapper;

    @Test
    void sameDedupeKeyProducesOneNotification() {
        User user = newUser("recipient");
        String dedupeKey = "MILESTONE_DUE_SOON:1:" + user.getId() + ":2030-01-01";

        notificationService.send(user.getId(), NotificationType.MILESTONE_DUE_SOON,
                "节点即将到期", "正文", null, null, null, dedupeKey);
        notificationService.send(user.getId(), NotificationType.MILESTONE_DUE_SOON,
                "节点即将到期", "正文", null, null, null, dedupeKey);

        long count = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, user.getId()));
        assertEquals(1, count);
    }
}
