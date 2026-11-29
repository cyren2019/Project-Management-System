package com.company.pms.audit.service;

import com.company.pms.user.domain.User;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 将审计行的 action + before/after 快照转成人类可读的项目动态。
 * 项目属性抽屉与统计看板共用同一套文案。
 */
@Component
public class ActivityDescriber {

    /** 项目属性 / 看板展示的动作集合：负责人变更、权限变更、转让与归档/恢复。 */
    public static final List<String> ACTIONS = List.of(
            "PROJECT_OWNER_CHANGED",
            "MEMBER_ADDED",
            "MEMBER_ROLE_CHANGED",
            "MEMBER_REMOVED",
            "PROJECT_TRANSFER_REQUESTED",
            "PROJECT_TRANSFER_ACCEPTED",
            "PROJECT_TRANSFER_REJECTED",
            "PROJECT_TRANSFER_CANCELED",
            "PROJECT_ARCHIVED",
            "PROJECT_RESTORED");

    private static final Map<String, String> ROLE_LABELS = Map.of(
            "OWNER", "负责人",
            "MANAGER", "管理者",
            "MEMBER", "成员",
            "VIEWER", "只读");

    private static final Map<String, String> GLOBAL_ROLE_LABELS = Map.of(
            "SYS_ADMIN", "系统管理员",
            "PROJECT_ADMIN", "项目管理员",
            "USER", "普通用户");

    public String describe(String action, Long entityId, Map<String, Object> before,
                           Map<String, Object> after, Map<Long, User> users) {
        return switch (action) {
            case "PROJECT_OWNER_CHANGED" -> "负责人由 " + name(users, value(before, "ownerId"))
                    + " 变更为 " + name(users, value(after, "ownerId"));
            case "MEMBER_ADDED" -> "添加成员 " + name(users, entityId)
                    + roleSuffix(value(after, "role"));
            case "MEMBER_ROLE_CHANGED" -> "将 " + name(users, entityId) + " 的角色由 "
                    + role(value(before, "role")) + " 调整为 " + role(value(after, "role"));
            case "MEMBER_REMOVED" -> "移除成员 " + name(users, entityId);
            case "PROJECT_TRANSFER_REQUESTED" -> "发起项目转让申请"
                    + userSuffix(users, value(after, "toUserId"));
            case "PROJECT_TRANSFER_ACCEPTED" -> "接受项目转让申请";
            case "PROJECT_TRANSFER_REJECTED" -> "拒绝项目转让申请";
            case "PROJECT_TRANSFER_CANCELED" -> "撤回项目转让申请";
            case "PROJECT_ARCHIVED" -> "归档了项目";
            case "PROJECT_RESTORED" -> "恢复了项目";
            case "USER_CREATED" -> "创建用户 " + text(after, "displayName")
                    + globalRoleSuffix(value(after, "globalRole"));
            case "USER_UPDATED" -> "更新用户 " + text(after, "displayName")
                    + globalRoleSuffix(value(after, "globalRole"));
            case "USER_PASSWORD_RESET" -> "重置用户 " + text(after, "username") + " 的密码";
            case "PASSWORD_CHANGED" -> "修改了自己的密码";
            case "DICTIONARY_CREATED" -> "新增字典项 " + text(after, "label")
                    + "（" + text(after, "code") + "）";
            case "DICTIONARY_UPDATED" -> "更新字典项 " + text(after, "label");
            case "DICTIONARY_DELETED" -> "删除字典项 " + text(before, "label")
                    + "（" + text(before, "code") + "）";
            case "TEMPLATE_CREATED" -> "新增模板 " + text(after, "name")
                    + " v" + text(after, "version");
            case "TEMPLATE_UPDATED" -> "更新模板 " + text(after, "name")
                    + " v" + text(after, "version");
            case "TEMPLATE_CLONED" -> "克隆模板 " + text(after, "name")
                    + " v" + text(after, "version");
            case "TEMPLATE_PUBLISHED" -> "发布模板 " + text(after, "name")
                    + " v" + text(after, "version");
            case "TEMPLATE_DELETED" -> "删除模板 " + text(before, "name")
                    + " v" + text(before, "version");
            case "SETTING_UPDATED" -> "更新系统参数："
                    + display(value(after, "keys"));
            case "UNHANDLED_EXCEPTION" -> "未处理异常 " + text(after, "exception")
                    + "：" + text(after, "message");
            case "ALERT_MILESTONE_DUE_SOON" -> "节点临期告警：" + text(after, "projectName")
                    + " / " + text(after, "milestoneName")
                    + "（" + text(after, "plannedDate") + "）";
            case "ALERT_MILESTONE_OVERDUE" -> "节点逾期告警：" + text(after, "projectName")
                    + " / " + text(after, "milestoneName")
                    + "（" + text(after, "plannedDate") + "）";
            case "ALERT_LOGIN_LOCKED" -> "登录失败次数过多已锁定：" + text(after, "username")
                    + "（" + text(after, "ip") + "）";
            case "ALERT_PASSWORD_CONFIRM_LOCKED" -> "密码确认失败次数过多已锁定";
            default -> action;
        };
    }

    /** 汇总描述时还需要加载哪些用户（操作者之外的关联人）。 */
    public Set<Long> relatedUserIds(String action, Long entityId,
                                    Map<String, Object> before, Map<String, Object> after) {
        Set<Long> ids = new HashSet<>();
        if (action != null && action.startsWith("MEMBER_") && entityId != null) {
            ids.add(entityId);
        }
        addLong(ids, value(before, "ownerId"));
        addLong(ids, value(after, "ownerId"));
        addLong(ids, value(after, "toUserId"));
        return ids;
    }

    private void addLong(Set<Long> ids, Object value) {
        Long id = toLong(value);
        if (id != null) {
            ids.add(id);
        }
    }

    private Object value(Map<String, Object> map, String key) {
        return map == null ? null : map.get(key);
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String name(Map<Long, User> users, Object idValue) {
        Long id = toLong(idValue);
        if (id == null) {
            return "-";
        }
        User user = users.get(id);
        return user == null ? "#" + id : user.getDisplayName();
    }

    private String role(Object value) {
        return value == null ? "-" : ROLE_LABELS.getOrDefault(String.valueOf(value), String.valueOf(value));
    }

    private String roleSuffix(Object value) {
        return value == null ? "" : "（" + role(value) + "）";
    }

    private String userSuffix(Map<Long, User> users, Object idValue) {
        Long id = toLong(idValue);
        return id == null ? "" : "（受让人：" + name(users, id) + "）";
    }

    private String text(Map<String, Object> map, String key) {
        Object value = value(map, key);
        return value == null || String.valueOf(value).isBlank() ? "-" : String.valueOf(value);
    }

    private String display(Object value) {
        if (value == null) {
            return "-";
        }
        if (value instanceof Collection<?> items) {
            return items.stream().map(String::valueOf).collect(Collectors.joining("、"));
        }
        return String.valueOf(value);
    }

    private String globalRoleSuffix(Object value) {
        if (value == null) {
            return "";
        }
        return "（" + GLOBAL_ROLE_LABELS.getOrDefault(String.valueOf(value), String.valueOf(value)) + "）";
    }
}
