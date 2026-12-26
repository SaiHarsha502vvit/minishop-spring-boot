package com.minishop.controller;

import com.minishop.repository.ShopUserRepository;
import com.minishop.security.SecurityConfig;
import com.minishop.service.AccountService;
import com.minishop.service.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({CatalogController.class, AuthController.class, AdminController.class})
@Import(SecurityConfig.class)
@ActiveProfiles("test")
class CatalogMvcTest {
    @Autowired MockMvc mvc;
    @MockitoBean CatalogService catalog;
    @MockitoBean AccountService accounts;
    @MockitoBean com.minishop.service.OrderService orders;
    @MockitoBean ShopUserRepository users;

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","email":"invalid","password":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(accounts);
    }

    @Test
    void authenticationAndCsrfErrorsHaveTheSameJsonShape() throws Exception {
        mvc.perform(get("/api/admin/products")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.path").value("/api/admin/products"));
        mvc.perform(post("/api/auth/register")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_REJECTED"));
    }

    @Test
    void malformedQueryHasJsonErrorResponse() throws Exception {
        mvc.perform(get("/api/products").param("size", "abc"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(catalog);
    }
}
