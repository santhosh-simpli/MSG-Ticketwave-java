package com.ticketwave.controller;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class UserAdminController {
    private final UserService userService;

    public UserAdminController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return userService.register(request);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }

    @GetMapping("/users/{id}")
    public UserResponse getUser(@PathVariable Long id,
                                @RequestHeader(value = "Authorization", required = false) String authorization,
                                @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        return userService.getUser(userService.resolveDemoActorId(authorization, actorUserId), id);
    }

    @GetMapping("/users")
    public List<UserResponse> users(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        return userService.users(userService.resolveDemoActorId(authorization, actorUserId));
    }

    @GetMapping("/audit")
    public List<AuditResponse> audit(@RequestHeader(value = "Authorization", required = false) String authorization,
                                     @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId) {
        return userService.auditLogs(userService.resolveDemoActorId(authorization, actorUserId));
    }
}
