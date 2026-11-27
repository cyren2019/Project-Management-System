package com.company.pms.notification.service;

import com.company.pms.notification.domain.Notification;

/**
 * Extension point for future email / WeCom delivery. V1 only ships the in-app channel.
 */
public interface NotificationChannel {

    String name();

    void deliver(Notification notification);
}
