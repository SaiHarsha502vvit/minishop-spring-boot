package com.minishop.controller;

import java.util.List;

import com.minishop.dto.ShopDtos.ReadWatchAlert;
import com.minishop.dto.ShopDtos.WatchView;
import com.minishop.security.ShopPrincipal;
import com.minishop.service.WatchlistService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/watchlist")
public class WatchlistController {
    private final WatchlistService watches;

    public WatchlistController(WatchlistService watches) {
        this.watches = watches;
    }

    @GetMapping
    public List<WatchView> list(@AuthenticationPrincipal ShopPrincipal user) {
        return watches.watches(user.id());
    }

    @GetMapping("/{productId}")
    public WatchView watch(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long productId) {
        return watches.watch(user.id(), productId);
    }

    @PutMapping("/{productId}")
    public WatchView follow(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long productId) {
        return watches.follow(user.id(), productId);
    }

    @DeleteMapping("/{productId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfollow(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long productId) {
        watches.unfollow(user.id(), productId);
    }

    @PatchMapping("/{productId}/read")
    public WatchView markRead(@AuthenticationPrincipal ShopPrincipal user, @PathVariable long productId,
                              @Valid @RequestBody ReadWatchAlert input) {
        return watches.markRead(user.id(), productId, input.notifiedAt());
    }
}
