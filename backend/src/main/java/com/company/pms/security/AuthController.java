package com.company.pms.security;

import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.user.dto.ChangePasswordRequest;
import com.company.pms.user.dto.UserDto;
import com.company.pms.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final UserService userService;
    private final LoginAttemptService loginAttemptService;

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("token", token.getToken());
        body.put("headerName", token.getHeaderName());
        body.put("parameterName", token.getParameterName());
        return body;
    }

    @PostMapping("/login")
    public UserDto login(@Valid @RequestBody LoginRequest request,
                         HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        String ip = clientIp(httpRequest);
        if (loginAttemptService.isLocked(username, ip)) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS, ErrorCodes.LOGIN_LOCKED,
                    "登录失败次数过多，请 15 分钟后再试");
        }
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, request.password()));
            HttpSession existingSession = httpRequest.getSession(false);
            if (existingSession != null) {
                existingSession.invalidate();
            }
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, httpRequest, httpResponse);
            loginAttemptService.onSuccess(username, ip);
            AppUserPrincipal principal = (AppUserPrincipal) authentication.getPrincipal();
            userService.touchLastLogin(principal.getId());
            return UserDto.from(userService.requireById(principal.getId()));
        } catch (AuthenticationException ex) {
            loginAttemptService.onFailure(username, ip);
            throw new BizException(HttpStatus.UNAUTHORIZED, ErrorCodes.INVALID_CREDENTIALS, "用户名或密码错误");
        }
    }

    @PostMapping("/logout")
    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.clearContext();
    }

    @GetMapping("/me")
    public UserDto me() {
        return UserDto.from(userService.requireById(SecurityUtils.currentUserId()));
    }

    @PostMapping("/change-password")
    public UserDto changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                  HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        AppUserPrincipal principal = SecurityUtils.currentUser();
        userService.changePassword(principal.getId(), request.oldPassword(), request.newPassword());
        AppUserPrincipal updated = new AppUserPrincipal(principal.getId(), principal.getUsername(),
                principal.getPassword(), principal.getDisplayName(), principal.getGlobalRole(), false, true);
        Authentication authentication = new UsernamePasswordAuthenticationToken(updated, null,
                updated.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);
        return UserDto.from(userService.requireById(principal.getId()));
    }

    private String clientIp(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
