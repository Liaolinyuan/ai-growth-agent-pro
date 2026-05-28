package cn.example.growthagent.controller;

import cn.example.growthagent.aspect.AuditLogAspect.Auditable;
import cn.example.growthagent.dto.*;
import cn.example.growthagent.service.AuthService;
import cn.example.growthagent.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CurrentUserService currentUserService;

    public AuthController(AuthService authService, CurrentUserService currentUserService) {
        this.authService = authService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/register")
    @Auditable(action = "REGISTER", targetType = "USER")
    public ApiResponse<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.success(authService.register(request.username(), request.displayName(), request.password()));
    }

    @PostMapping("/login")
    @Auditable(action = "LOGIN", targetType = "USER")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success(authService.login(request.username(), request.password()));
    }

    @GetMapping("/me")
    public ApiResponse<UserInfo> me() {
        return ApiResponse.success(authService.me(currentUserService.currentUserId()));
    }

    @GetMapping("/users")
    public ApiResponse<List<UserInfo>> listUsers() {
        currentUserService.requireAdmin();
        return ApiResponse.success(authService.listUsers());
    }

    @PostMapping("/logout")
    @Auditable(action = "LOGOUT", targetType = "USER")
    public ApiResponse<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @RequestHeader(value = "X-User-Token", required = false) String legacyToken) {
        authService.logout(authorization != null ? authorization : legacyToken);
        return ApiResponse.success();
    }

    @PutMapping("/users/{userId}/role")
    @Auditable(action = "UPDATE_ROLE", targetType = "USER")
    public ApiResponse<Void> updateRole(@PathVariable Long userId, @Valid @RequestBody RoleUpdateRequest request) {
        currentUserService.requireAdmin();
        authService.updateRole(userId, request.role());
        return ApiResponse.success();
    }
}
