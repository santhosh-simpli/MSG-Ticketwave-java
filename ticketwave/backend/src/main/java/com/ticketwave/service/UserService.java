package com.ticketwave.service;

import com.ticketwave.dto.ApiDtos.*;
import com.ticketwave.entity.*;
import com.ticketwave.exception.BusinessRuleException;
import com.ticketwave.exception.ForbiddenException;
import com.ticketwave.exception.NotFoundException;
import com.ticketwave.repository.AuditLogRepository;
import com.ticketwave.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;

    public UserService(UserRepository userRepository, AuditLogRepository auditLogRepository) {
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (request.role() != Role.CUSTOMER) {
            throw new ForbiddenException("Public registration can only create CUSTOMER users");
        }
        userRepository.findByUsername(request.username()).ifPresent(user -> {
            throw new BusinessRuleException("Username already exists");
        });
        User user = new User();
        user.setUsername(request.username());
        user.setPasswordHash(hash(request.password()));
        user.setEmail(request.email());
        user.setRole(request.role());
        user.setCreatedAt(LocalDateTime.now());
        User saved = userRepository.save(user);
        audit(saved.getUserId(), "REGISTER", "User", saved.getUserId().toString(), "User registered: " + saved.getUsername());
        return toUserResponse(saved);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new BusinessRuleException("Invalid username or password"));
        if (!user.getPasswordHash().equals(hash(request.password()))) {
            throw new BusinessRuleException("Invalid username or password");
        }
        return new LoginResponse(user.getUserId(), user.getUsername(), user.getRole(), demoToken(user));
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

    public Long resolveDemoActorId(String authorizationHeader, Long actorUserId) {
        if (actorUserId != null) {
            return actorUserId;
        }
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            throw new ForbiddenException("Actor user id or demo token is required");
        }
        String token = authorizationHeader.startsWith("Bearer ")
                ? authorizationHeader.substring("Bearer ".length())
                : authorizationHeader;
        int idSeparator = token.lastIndexOf('-');
        if (!token.startsWith("demo-token-") || idSeparator < 0 || idSeparator == token.length() - 1) {
            throw new ForbiddenException("Invalid demo token");
        }
        try {
            Long resolvedUserId = Long.parseLong(token.substring(idSeparator + 1));
            User user = userRepository.findById(resolvedUserId)
                    .orElseThrow(() -> new ForbiddenException("Invalid demo token"));
            if (!token.equals(demoToken(user))) {
                throw new ForbiddenException("Invalid demo token");
            }
            return resolvedUserId;
        } catch (NumberFormatException ex) {
            throw new ForbiddenException("Invalid demo token");
        }
    }

    public Long resolveOptionalDemoActorId(String authorizationHeader, Long actorUserId) {
        if (actorUserId == null && (authorizationHeader == null || authorizationHeader.isBlank())) {
            return null;
        }
        return resolveDemoActorId(authorizationHeader, actorUserId);
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(user.getUserId(), user.getUsername(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }

    private static String demoToken(User user) {
        return "demo-token-" + user.getRole().name().toLowerCase() + "-" + user.getUserId();
    }

    public static String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to hash password", ex);
        }
    }
}
