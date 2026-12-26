package com.minishop.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.minishop.dto.ShopDtos.Identity;
import com.minishop.dto.ShopDtos.RegisterInput;
import com.minishop.entity.ShopUser;
import com.minishop.entity.ShopUser.Role;
import com.minishop.exception.ShopException;
import com.minishop.repository.ShopUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final ShopUserRepository users;
    private final PasswordEncoder encoder;

    public AccountService(ShopUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional
    public Identity register(RegisterInput input) {
        String email = input.email().strip().toLowerCase(Locale.ROOT);
        int bytes = input.password().getBytes(StandardCharsets.UTF_8).length;
        if (bytes < 8 || bytes > 72) {
            throw ShopException.invalid("Password must contain 8 to 72 UTF-8 bytes.");
        }
        if (users.existsByEmail(email)) {
            throw duplicateEmail();
        }
        var user = new ShopUser(input.name().strip(), email, encoder.encode(input.password()), Role.CUSTOMER);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException conflict) {
            throw duplicateEmail();
        }
        return new Identity(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }

    private ShopException duplicateEmail() {
        return ShopException.conflict("EMAIL_IN_USE", "That email is already registered.");
    }
}
