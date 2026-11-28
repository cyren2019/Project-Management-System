package com.company.pms.system;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
@RequiredArgsConstructor
public class SystemController {

    private final ReleaseChecker releaseChecker;

    /** 最新发布版本；查不到时两个字段均为 null，前端据此静默降级。 */
    @GetMapping("/latest-release")
    public ReleaseChecker.LatestRelease latestRelease() {
        return releaseChecker.latest();
    }
}
