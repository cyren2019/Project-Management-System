package com.company.pms.user.controller;

import com.company.pms.user.dto.UserLookupItem;
import com.company.pms.user.service.UserService;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserLookupController {

    private final UserService userService;

    @GetMapping("/lookup")
    public List<UserLookupItem> lookup(@RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String ids) {
        if (ids != null && !ids.isBlank()) {
            return userService.lookupByIds(parseIds(ids));
        }
        return userService.lookup(keyword);
    }

    /** 解析 `ids=1,2,3`，非法片段忽略；一次最多查 200 个。 */
    private List<Long> parseIds(String ids) {
        List<Long> parsed = new ArrayList<>();
        for (String part : ids.split(",")) {
            String value = part.trim();
            if (value.isEmpty() || parsed.size() >= 200) {
                continue;
            }
            try {
                parsed.add(Long.valueOf(value));
            } catch (NumberFormatException ignored) {
                // 忽略非法 id
            }
        }
        return parsed;
    }
}
