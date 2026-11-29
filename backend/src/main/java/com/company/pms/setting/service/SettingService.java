package com.company.pms.setting.service;

import com.company.pms.audit.service.AuditService;
import com.company.pms.common.AppSettingKeys;
import com.company.pms.common.BizException;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.setting.domain.AppSetting;
import com.company.pms.setting.mapper.AppSettingMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SettingService {

    private final AppSettingMapper appSettingMapper;
    private final AuditService auditService;

    public boolean getBoolean(String key, boolean defaultValue) {
        AppSetting setting = appSettingMapper.selectById(key);
        if (setting == null || setting.getValue() == null) {
            return defaultValue;
        }
        Object raw = setting.getValue().get("value");
        if (raw == null) {
            raw = setting.getValue().get(key);
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw != null) {
            return Boolean.parseBoolean(raw.toString());
        }
        return defaultValue;
    }

    public int getInt(String key, int defaultValue) {
        AppSetting setting = appSettingMapper.selectById(key);
        if (setting == null || setting.getValue() == null) {
            return defaultValue;
        }
        Object raw = setting.getValue().get("value");
        if (raw == null) {
            raw = setting.getValue().get(key);
        }
        if (raw instanceof Number n) {
            return n.intValue();
        }
        if (raw != null) {
            try {
                return Integer.parseInt(raw.toString());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    public Map<String, Object> all() {
        Map<String, Object> result = new LinkedHashMap<>();
        appSettingMapper.selectList(null).forEach(setting -> result.put(setting.getKey(), unwrap(setting)));
        return result;
    }

    public Map<String, Object> publicSettings() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("allowUserCreateProject",
                getBoolean(AppSettingKeys.ALLOW_USER_CREATE_PROJECT, true));
        result.put("reminderDays", getInt(AppSettingKeys.REMINDER_DAYS, 3));
        return result;
    }

    @Transactional
    public Map<String, Object> update(Map<String, Object> values, Long userId) {
        if (values == null || values.isEmpty()) {
            throw BizException.badRequest("没有需要更新的参数");
        }
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            validate(entry.getKey(), entry.getValue());
            AppSetting setting = new AppSetting();
            setting.setKey(entry.getKey());
            setting.setValue(Map.of("value", entry.getValue()));
            setting.setUpdatedBy(userId);
            AppSetting existing = appSettingMapper.selectById(entry.getKey());
            if (existing == null) {
                appSettingMapper.insert(setting);
            } else {
                setting.setCreatedAt(existing.getCreatedAt());
                appSettingMapper.updateById(setting);
            }
        }
        auditService.record(LogCategory.SYSTEM.name(), "SETTING_UPDATED",
                AuditService.SETTING, 0L, null,
                Map.of("keys", values.keySet().stream().sorted().toList()));
        return all();
    }

    private Object unwrap(AppSetting setting) {
        if (setting.getValue() == null) {
            return null;
        }
        Object value = setting.getValue().get("value");
        return value != null ? value : setting.getValue().get(setting.getKey());
    }

    private void validate(String key, Object value) {
        switch (key) {
            case AppSettingKeys.ALLOW_USER_CREATE_PROJECT -> {
                if (!(value instanceof Boolean)) {
                    throw BizException.badRequest("allow_user_create_project 必须为布尔值");
                }
            }
            case AppSettingKeys.REMINDER_DAYS -> {
                if (!(value instanceof Number number) || number.intValue() < 0 || number.intValue() > 30) {
                    throw BizException.badRequest("reminder_days 必须为 0-30 的整数");
                }
            }
            default -> throw BizException.badRequest("不支持的参数: " + key);
        }
    }
}
