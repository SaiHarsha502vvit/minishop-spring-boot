package com.minishop.service;

import com.minishop.dto.ShopDtos.RegisterInput;
import com.minishop.entity.ShopUser;
import com.minishop.exception.ShopException;
import com.minishop.repository.ShopUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    @Mock ShopUserRepository users;
    @Mock PasswordEncoder encoder;
    AccountService accounts;

    @BeforeEach
    void setup() {
        accounts = new AccountService(users, encoder);
    }

    @Test
    void rejectsPasswordsLongerThanBcryptByteLimit() {
        var input = new RegisterInput("Asha", "asha@example.test", "é".repeat(37));
        assertThatThrownBy(() -> accounts.register(input))
                .isInstanceOfSatisfying(ShopException.class, error -> assertThat(error.status().value()).isEqualTo(400));
        verifyNoInteractions(users, encoder);
    }

    @Test
    void mapsConcurrentEmailInsertToSameConflictAsAnExistingAccount() {
        var input = new RegisterInput("Asha", "ASHA@example.test", "valid-password");
        when(encoder.encode(input.password())).thenReturn("encoded");
        when(users.saveAndFlush(any(ShopUser.class))).thenThrow(new DataIntegrityViolationException("duplicate"));
        assertThatThrownBy(() -> accounts.register(input))
                .isInstanceOfSatisfying(ShopException.class, error -> assertThat(error.code()).isEqualTo("EMAIL_IN_USE"));
        verify(users).existsByEmail("asha@example.test");
        verify(users).saveAndFlush(argThat(user -> user.getPasswordHash().equals("encoded")
                && user.getRole() == ShopUser.Role.CUSTOMER));
    }
}
