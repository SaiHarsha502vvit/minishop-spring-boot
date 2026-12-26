package com.minishop.security;

import java.util.List;

import com.minishop.dto.ShopDtos.Identity;
import com.minishop.entity.ShopUser;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

public class ShopPrincipal extends User {
    private final long id;
    private final String name;
    private final ShopUser.Role role;

    public ShopPrincipal(ShopUser user) {
        super(user.getEmail(), user.getPasswordHash(), List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
        id = user.getId();
        name = user.getName();
        role = user.getRole();
    }

    public long id() { return id; }

    public Identity identity() {
        return new Identity(id, name, getUsername(), role);
    }
}
