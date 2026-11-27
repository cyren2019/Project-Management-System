package com.company.pms.notification.service;

import com.company.pms.notification.domain.Notification;
import org.springframework.stereotype.Component;

@Component
public class InAppNotificationChannel implements NotificationChannel {

    @Override
    public String name() {
        return "IN_APP";
    }

    @Override
    public void deliver(Notification notification) {
        // The notification row itself is the in-app inbox entry; nothing else to do.
    }
}
