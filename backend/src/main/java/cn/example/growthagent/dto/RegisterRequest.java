package cn.example.growthagent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "用户名不能为空") String username,
        @NotBlank(message = "显示名不能为空") String displayName,
        @NotBlank(message = "密码不能为空") @Size(min = 6, message = "密码至少6位") String password
) {}
