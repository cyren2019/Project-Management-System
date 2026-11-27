package com.company.pms.user.controller;

import com.company.pms.user.dto.UserLookupItem;
import com.company.pms.user.service.UserService;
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
    public List<UserLookupItem> lookup(@RequestParam(required = false) String keyword) {
        return userService.lookup(keyword);
    }
}
