package com.company.pms.security;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

@Getter
public class AppUserPrincipal implements UserDetails, Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final String password;
    private final String displayName;
    private final String globalRole;
    private final boolean mustChangePassword;
    private final boolean enabled;

    public AppUserPrincipal(Long id, String username, String password, String displayName,
                            String globalRole, boolean mustChangePassword, boolean enabled) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.displayName = displayName;
        this.globalRole = globalRole;
        this.mustChangePassword = mustChangePassword;
        this.enabled = enabled;
    }

    public boolean isGlobalAdmin() {
        return "SYS_ADMIN".equals(globalRole) || "PROJECT_ADMIN".equals(globalRole);
    }

    public boolean isSysAdmin() {
        return "SYS_ADMIN".equals(globalRole);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + globalRole));
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }
}
