package com.company.pms.security;

import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static AppUserPrincipal currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AppUserPrincipal principal) {
            return principal;
        }
        throw new BizException(org.springframework.http.HttpStatus.UNAUTHORIZED, ErrorCodes.UNAUTHORIZED,
                "请先登录");
    }

    public static Long currentUserId() {
        return currentUser().getId();
    }

    public static boolean isGlobalAdmin() {
        return currentUser().isGlobalAdmin();
    }
}
