package com.company.pms.notification.controller;

import com.company.pms.common.PageResult;
import com.company.pms.notification.dto.NotificationDto;
import com.company.pms.notification.dto.UnreadCountDto;
import com.company.pms.notification.service.NotificationService;
import com.company.pms.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public PageResult<NotificationDto> list(@RequestParam(defaultValue = "false") boolean unreadOnly,
                                            @RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "20") long size) {
        return notificationService.list(SecurityUtils.currentUserId(), unreadOnly, page, size);
    }

    @GetMapping("/unread-count")
    public UnreadCountDto unreadCount() {
        return new UnreadCountDto(notificationService.unreadCount(SecurityUtils.currentUserId()));
    }

    @PostMapping("/{id}/read")
    public void markRead(@PathVariable Long id) {
        notificationService.markRead(id, SecurityUtils.currentUserId());
    }

    @PostMapping("/read-all")
    public void markAllRead() {
        notificationService.markAllRead(SecurityUtils.currentUserId());
    }
}
