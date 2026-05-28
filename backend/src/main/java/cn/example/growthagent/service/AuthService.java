package cn.example.growthagent.service;

import cn.example.growthagent.dto.LoginResponse;
import cn.example.growthagent.dto.UserInfo;
import cn.example.growthagent.entity.User;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.repository.UserRepository;
import cn.example.growthagent.util.JwtUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class AuthService {

    private static final String LOGIN_ATTEMPTS_PREFIX = "login:attempts:";
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final int LOGIN_LOCKOUT_MINUTES = 5;

    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final RedisCacheService redisCacheService;

    public AuthService(UserRepository userRepository, JwtUtil jwtUtil, RedisCacheService redisCacheService) {
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.redisCacheService = redisCacheService;
    }

    /**
     * 注册新用户（需要密码）
     */
    public LoginResponse register(String username, String displayName, String password) {
        if (userRepository.findByUsername(username).isPresent()) {
            throw BusinessException.badRequest("用户名已存在");
        }
        String role = userRepository.existsAny() ? "USER" : "ADMIN";
        String hash = passwordEncoder.encode(password);
        User user = userRepository.createWithPassword(username, displayName, role, hash);
        String jwt = jwtUtil.generateToken(user.id(), user.username(), user.role());
        userRepository.updateToken(user.id(), jwt);
        return new LoginResponse(user.id(), user.username(), user.displayName(), user.role(), jwt);
    }

    /**
     * 密码登录，带频率限制
     */
    public LoginResponse login(String username, String password) {
        // 检查登录频率限制
        String attemptsKey = LOGIN_ATTEMPTS_PREFIX + username;
        Integer attemptsValue = redisCacheService.getInt(attemptsKey);
        int attempts = attemptsValue != null ? attemptsValue : 0;

        if (attempts >= MAX_LOGIN_ATTEMPTS) {
            throw BusinessException.badRequest("登录尝试过于频繁，请" + LOGIN_LOCKOUT_MINUTES + "分钟后再试");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> {
                    recordAttempt(attemptsKey, attempts);
                    throw BusinessException.badRequest("用户名或密码错误");
                });

        if (user.passwordHash() == null || user.passwordHash().isBlank()) {
            // Legacy user without password — need to set password first
            throw BusinessException.badRequest("该账户需要通过注册接口设置密码");
        }

        if (!passwordEncoder.matches(password, user.passwordHash())) {
            recordAttempt(attemptsKey, attempts);
            throw BusinessException.badRequest("用户名或密码错误");
        }

        // 登录成功，清除失败计数
        redisCacheService.delete(attemptsKey);

        String jwt = jwtUtil.generateToken(user.id(), user.username(), user.role());
        userRepository.updateToken(user.id(), jwt);
        return new LoginResponse(user.id(), user.username(), user.displayName(), user.role(), jwt);
    }

    private void recordAttempt(String key, int current) {
        int newAttempts = current + 1;
        redisCacheService.setString(key, String.valueOf(newAttempts), LOGIN_LOCKOUT_MINUTES, TimeUnit.MINUTES);
    }

    public void logout(String authorizationHeader) {
        if (authorizationHeader == null || authorizationHeader.isBlank()) {
            return;
        }
        String token = authorizationHeader.startsWith("Bearer ")
                ? authorizationHeader.substring(7)
                : authorizationHeader;
        redisCacheService.blacklistToken(token);
    }

    public UserInfo me(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> BusinessException.notFound("用户不存在"));
        return new UserInfo(user.id(), user.username(), user.displayName(), user.role(), user.createdAt());
    }

    public List<UserInfo> listUsers() {
        return userRepository.findAll().stream()
                .map(u -> new UserInfo(u.id(), u.username(), u.displayName(), u.role(), u.createdAt()))
                .toList();
    }

    public void updateRole(Long userId, String role) {
        if (!"ADMIN".equals(role) && !"USER".equals(role)) {
            throw new BusinessException("角色只能是 ADMIN 或 USER");
        }
        userRepository.updateRole(userId, role);
    }
}
