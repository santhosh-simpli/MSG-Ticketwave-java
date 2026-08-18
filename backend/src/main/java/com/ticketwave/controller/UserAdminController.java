package com.ticketwave.controller;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.exception.ForbiddenException;
import com.ticketwave.service.UserService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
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

    @PostMapping("/logout")
    public Map<String, String> logout(@RequestHeader(value = "Authorization", required = false) String authorization,
                                      @Valid @RequestBody(required = false) LogoutRequest request) {
        String token = authorization != null && !authorization.isBlank()
                ? authorization
                : request == null ? null : request.token();
        if (token == null || token.isBlank()) {
            throw new ForbiddenException("Auth token is required");
        }
        userService.logout(token);
        return Map.of("message", "Logged out successfully");
    }

    @GetMapping("/profile")
    public UserResponse profile(@RequestHeader("Authorization") String authorization) {
        return userService.profile(authorization);
    }

    @PutMapping("/profile")
    public UserResponse updateProfile(@RequestHeader("Authorization") String authorization,
                                      @Valid @RequestBody ProfileUpdateRequest request) {
        return userService.updateProfile(authorization, request);
    }

    @PostMapping("/change-password")
    public Map<String, String> changePassword(@RequestHeader("Authorization") String authorization,
                                              @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(authorization, request);
        return Map.of("message", "Password changed successfully");
    }

    @PostMapping("/forgot-password")
    public ForgotPasswordResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return userService.forgotPassword(request);
    }

    @PostMapping("/reset-password")
    public Map<String, String> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(request);
        return Map.of("message", "Password reset successfully");
    }

    @GetMapping("/roles")
    public List<RoleResponse> roles() {
        return userService.roles();
    }

    @PostMapping("/roles/assign")
    public UserResponse assignRole(@RequestHeader(value = "Authorization", required = false) String authorization,
                                   @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId,
                                   @Valid @RequestBody AssignRoleRequest request) {
        return userService.assignRole(userService.resolveDemoActorId(authorization, actorUserId), request);
    }

    @PutMapping("/users/{id}/active")
    public UserResponse setActive(@PathVariable Long id,
                                  @RequestHeader(value = "Authorization", required = false) String authorization,
                                  @RequestHeader(value = "X-Actor-User-Id", required = false) Long actorUserId,
                                  @Valid @RequestBody UserStatusRequest request) {
        return userService.setActive(userService.resolveDemoActorId(authorization, actorUserId), id, request.active());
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
