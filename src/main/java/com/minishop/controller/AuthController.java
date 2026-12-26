package com.minishop.controller;

import com.minishop.dto.ShopDtos.*;
import com.minishop.security.ShopPrincipal;
import com.minishop.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AccountService accounts;

    public AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/csrf")
    public Csrf csrf(CsrfToken token) {
        return new Csrf(token.getHeaderName(), token.getToken());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Identity register(@Valid @RequestBody RegisterInput input) {
        return accounts.register(input);
    }

    @GetMapping("/me")
    public Identity me(@AuthenticationPrincipal ShopPrincipal principal) {
        return principal.identity();
    }
}
