package com.company.pms.setting.controller;

import com.company.pms.security.SecurityUtils;
import com.company.pms.setting.service.SettingService;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SettingController {

    private final SettingService settingService;

    @GetMapping("/api/settings/public")
    public Map<String, Object> publicSettings() {
        return settingService.publicSettings();
    }

    @GetMapping("/api/admin/settings")
    public Map<String, Object> all() {
        return settingService.all();
    }

    @PutMapping("/api/admin/settings")
    public Map<String, Object> update(@RequestBody Map<String, Object> values) {
        return settingService.update(values, SecurityUtils.currentUserId());
    }
}
