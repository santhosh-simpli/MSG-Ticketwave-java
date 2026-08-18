package com.ticketwave.service;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.entity.*;
import com.ticketwave.exception.BusinessRuleException;
import com.ticketwave.exception.ForbiddenException;
import com.ticketwave.exception.NotFoundException;
import com.ticketwave.repository.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int PASSWORD_ITERATIONS = 120_000;
    private static final int PASSWORD_KEY_BITS = 256;
    private static final int SESSION_HOURS = 8;
    private static final int REMEMBER_ME_DAYS = 30;
    private static final int RESET_MINUTES = 30;

    private final UserRepository userRepository;
    private final UserRoleRepository roleRepository;
    private final AuthSessionRepository sessionRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final AuditLogRepository auditLogRepository;

    public UserService(UserRepository userRepository,
                       UserRoleRepository roleRepository,
                       AuthSessionRepository sessionRepository,
                       PasswordResetTokenRepository resetTokenRepository,
                       AuditLogRepository auditLogRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.sessionRepository = sessionRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (!request.password().equals(request.confirmPassword())) {
            throw new BusinessRuleException("Password and confirm password must match");
        }
        if (userRepository.existsByUsername(request.username())) {
            throw new BusinessRuleException("Username already exists");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new BusinessRuleException("Email already exists");
        }
        Role role = request.role() == null ? Role.USER : request.role();
        User user = new User();
        user.setFirstName(clean(request.firstName()));
        user.setLastName(clean(request.lastName()));
        user.setUsername(clean(request.username()));
        user.setPasswordHash(hash(request.password()));
        user.setEmail(clean(request.email()).toLowerCase());
        user.setMobileNumber(clean(request.mobileNumber()));
        user.setRole(role);
        user.setRoleRecord(roleRecord(role));
        user.setActive(true);
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(user.getCreatedAt());
        User saved = userRepository.save(user);
        audit(saved.getUserId(), "REGISTER", "User", saved.getUserId().toString(), "User registered: " + saved.getUsername());
        return toUserResponse(saved);
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsernameOrEmail(request.username(), request.username().toLowerCase())
                .orElseThrow(() -> new BusinessRuleException("Invalid username or password"));
        if (!user.isActive()) {
            throw new ForbiddenException("Account is inactive");
        }
        if (!passwordMatches(request.password(), user.getPasswordHash())) {
            throw new BusinessRuleException("Invalid username or password");
        }
        if (!user.getPasswordHash().startsWith("pbkdf2$")) {
            user.setPasswordHash(hash(request.password()));
            user.setUpdatedAt(LocalDateTime.now());
        }
        String token = "demo-token-" + user.getRole().name().toLowerCase() + "-" + user.getUserId() + "." + randomToken();
        AuthSession session = new AuthSession();
        session.setUser(user);
        session.setTokenHash(sha256(token));
        session.setIssuedAt(LocalDateTime.now());
        session.setExpiresAt(request.rememberMe()
                ? session.getIssuedAt().plusDays(REMEMBER_ME_DAYS)
                : session.getIssuedAt().plusHours(SESSION_HOURS));
        session.setActive(true);
        sessionRepository.save(session);
        audit(user.getUserId(), "LOGIN", "User", user.getUserId().toString(), "User logged in");
        return new LoginResponse(user.getUserId(), user.getUsername(), user.getRole(), token);
    }

    @Transactional
    public void logout(String token) {
        sessionRepository.findByTokenHashAndActiveTrue(sha256(stripBearer(token))).ifPresent(session -> {
            session.setActive(false);
            sessionRepository.save(session);
            audit(session.getUser().getUserId(), "LOGOUT", "User", session.getUser().getUserId().toString(), "User logged out");
        });
    }

    @Transactional(readOnly = true)
    public UserResponse profile(String token) {
        return toUserResponse(authenticatedUser(token));
    }

    @Transactional
    public UserResponse updateProfile(String token, ProfileUpdateRequest request) {
        User user = authenticatedUser(token);
        userRepository.findByEmail(request.email().toLowerCase()).ifPresent(existing -> {
            if (!existing.getUserId().equals(user.getUserId())) {
                throw new BusinessRuleException("Email already exists");
            }
        });
        user.setFirstName(clean(request.firstName()));
        user.setLastName(clean(request.lastName()));
        user.setEmail(clean(request.email()).toLowerCase());
        user.setMobileNumber(clean(request.mobileNumber()));
        user.setUpdatedAt(LocalDateTime.now());
        audit(user.getUserId(), "PROFILE_UPDATED", "User", user.getUserId().toString(), "User profile updated");
        return toUserResponse(userRepository.save(user));
    }

    @Transactional
    public void changePassword(String token, ChangePasswordRequest request) {
        User user = authenticatedUser(token);
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessRuleException("Password and confirm password must match");
        }
        if (!passwordMatches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("Current password is incorrect");
        }
        user.setPasswordHash(hash(request.newPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
        audit(user.getUserId(), "PASSWORD_CHANGED", "User", user.getUserId().toString(), "User changed password");
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest request) {
        User user = userRepository.findByEmail(request.email().toLowerCase())
                .orElseThrow(() -> new NotFoundException("User not found for email"));
        String token = randomToken();
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(sha256(token));
        resetToken.setExpiresAt(LocalDateTime.now().plusMinutes(RESET_MINUTES));
        resetToken.setUsed(false);
        resetTokenRepository.save(resetToken);
        audit(user.getUserId(), "PASSWORD_RESET_REQUESTED", "User", user.getUserId().toString(), "Password reset requested");
        return new ForgotPasswordResponse("Password reset token generated. In production this token is emailed.", token);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new BusinessRuleException("Password and confirm password must match");
        }
        PasswordResetToken token = resetTokenRepository.findByTokenHashAndUsedFalse(sha256(request.token()))
                .orElseThrow(() -> new BusinessRuleException("Invalid or used reset token"));
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessRuleException("Reset token has expired");
        }
        User user = token.getUser();
        user.setPasswordHash(hash(request.newPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        token.setUsed(true);
        userRepository.save(user);
        resetTokenRepository.save(token);
        audit(user.getUserId(), "PASSWORD_RESET_COMPLETED", "User", user.getUserId().toString(), "Password reset completed");
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long actorUserId, Long id) {
        requireRole(actorUserId, Role.ADMIN);
        return userRepository.findById(id).map(this::toUserResponse)
                .orElseThrow(() -> new NotFoundException("User not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> users(Long actorUserId) {
        requireRole(actorUserId, Role.ADMIN);
        return userRepository.findAll().stream().map(this::toUserResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<RoleResponse> roles() {
        return roleRepository.findAll().stream()
                .map(role -> new RoleResponse(role.getRoleId(), role.getRoleName(), role.getDescription()))
                .toList();
    }

    @Transactional
    public UserResponse assignRole(Long actorUserId, AssignRoleRequest request) {
        requireRole(actorUserId, Role.ADMIN);
        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new NotFoundException("User not found: " + request.userId()));
        UserRole roleRecord = roleRepository.findById(request.roleId())
                .orElseThrow(() -> new NotFoundException("Role not found: " + request.roleId()));
        Role role = toEnumRole(roleRecord.getRoleName());
        user.setRole(role);
        user.setRoleRecord(roleRecord);
        user.setUpdatedAt(LocalDateTime.now());
        User saved = userRepository.save(user);
        audit(actorUserId, "ROLE_ASSIGNED", "User", saved.getUserId().toString(), "Assigned role " + roleRecord.getRoleName());
        return toUserResponse(saved);
    }

    @Transactional
    public UserResponse setActive(Long actorUserId, Long userId, boolean active) {
        requireRole(actorUserId, Role.ADMIN);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));
        user.setActive(active);
        user.setUpdatedAt(LocalDateTime.now());
        audit(actorUserId, active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "User", userId.toString(),
                "User active status changed to " + active);
        return toUserResponse(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public List<AuditResponse> auditLogs(Long actorUserId) {
        requireRole(actorUserId, Role.ADMIN);
        return auditLogRepository.findAll().stream()
                .map(log -> new AuditResponse(log.getAuditId(), log.getActorUserId(), log.getAction(), log.getEntityType(),
                        log.getEntityId(), log.getMessage(), log.getCreatedAt()))
                .toList();
    }

    @Transactional
    public void audit(Long actorUserId, String action, String entityType, String entityId, String message) {
        AuditLog log = new AuditLog();
        log.setActorUserId(actorUserId);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setMessage(message);
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public User actor(Long actorUserId) {
        if (actorUserId == null) {
            throw new ForbiddenException("Actor user id or demo token is required");
        }
        return userRepository.findById(actorUserId)
                .orElseThrow(() -> new ForbiddenException("Actor user not found: " + actorUserId));
    }

    @Transactional(readOnly = true)
    public void requireRole(Long actorUserId, Role... allowedRoles) {
        User actor = actor(actorUserId);
        boolean allowed = Arrays.stream(allowedRoles).anyMatch(role -> role == actor.getRole());
        if (!allowed) {
            throw new ForbiddenException("Role " + actor.getRole() + " is not allowed for this action");
        }
    }

    @Transactional(readOnly = true)
    public Long resolveDemoActorId(String authorizationHeader, Long actorUserId) {
        if (actorUserId != null) {
            return actorUserId;
        }
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new ForbiddenException("Actor user id or demo token is required");
        }
        String token = stripBearer(authorizationHeader);
        return sessionRepository.findByTokenHashAndActiveTrue(sha256(token))
                .filter(session -> session.getExpiresAt().isAfter(LocalDateTime.now()))
                .map(session -> session.getUser().getUserId())
                .orElseGet(() -> resolveLegacyDemoActorId(token));
    }

    private Long resolveLegacyDemoActorId(String token) {
        int idSeparator = token.lastIndexOf('-');
        if (!token.startsWith("demo-token-") || idSeparator < 0 || idSeparator == token.length() - 1) {
            throw new ForbiddenException("Invalid demo token");
        }
        try {
            Long tokenUserId = Long.parseLong(token.substring(idSeparator + 1));
            User user = userRepository.findById(tokenUserId)
                    .orElseThrow(() -> new ForbiddenException("Invalid demo token"));
            String expectedToken = "demo-token-" + user.getRole().name().toLowerCase() + "-" + user.getUserId();
            if (!expectedToken.equals(token)) {
                throw new ForbiddenException("Invalid demo token");
            }
            return tokenUserId;
        } catch (NumberFormatException ex) {
            throw new ForbiddenException("Invalid demo token");
        }
    }

    private User authenticatedUser(String token) {
        String cleanToken = stripBearer(token);
        AuthSession session = sessionRepository.findByTokenHashAndActiveTrue(sha256(cleanToken))
                .orElseThrow(() -> new ForbiddenException("Invalid or expired auth token"));
        if (session.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ForbiddenException("Invalid or expired auth token");
        }
        User user = session.getUser();
        if (!user.isActive()) {
            throw new ForbiddenException("Account is inactive");
        }
        return user;
    }

    private UserResponse toUserResponse(User user) {
        Long roleId = user.getRoleRecord() == null ? null : user.getRoleRecord().getRoleId();
        return new UserResponse(user.getUserId(), user.getUsername(), user.getEmail(), user.getRole(), user.getCreatedAt(),
                user.getFirstName(), user.getLastName(), user.getMobileNumber(), roleId, user.isActive(), user.getUpdatedAt());
    }

    private UserRole roleRecord(Role role) {
        return roleRepository.findByRoleNameIgnoreCase(role.name())
                .orElseThrow(() -> new BusinessRuleException("Role is not configured: " + role.name()));
    }

    private static Role toEnumRole(String roleName) {
        try {
            return Role.valueOf(roleName.toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException("Unsupported role: " + roleName);
        }
    }

    private static boolean passwordMatches(String rawPassword, String storedHash) {
        if (storedHash != null && storedHash.startsWith("pbkdf2$")) {
            String[] parts = storedHash.split("\\$");
            if (parts.length != 4) {
                return false;
            }
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            return MessageDigest.isEqual(expected, pbkdf2(rawPassword, salt, iterations));
        }
        return sha256(rawPassword).equals(storedHash);
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String stripBearer(String token) {
        if (token == null || token.isBlank()) {
            throw new ForbiddenException("Auth token is required");
        }
        return token.startsWith("Bearer ") ? token.substring("Bearer ".length()) : token;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    public static String hash(String value) {
        byte[] salt = new byte[16];
        SECURE_RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(value, salt, PASSWORD_ITERATIONS);
        return "pbkdf2$" + PASSWORD_ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to hash value", ex);
        }
    }

    private static byte[] pbkdf2(String value, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(value.toCharArray(), salt, iterations, PASSWORD_KEY_BITS);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to hash password", ex);
        }
    }
}
