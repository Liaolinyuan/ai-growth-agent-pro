package cn.example.growthagent.service;

import cn.example.growthagent.dto.LoginResponse;
import cn.example.growthagent.dto.UserInfo;
import cn.example.growthagent.entity.User;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.repository.UserRepository;
import cn.example.growthagent.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.doNothing;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private JwtUtil jwtUtil;
    @Mock
    private RedisCacheService redisCacheService;

    @InjectMocks
    private AuthService authService;

    private User testUser;
    private LocalDateTime now = LocalDateTime.now();

    @BeforeEach
    void setUp() {
        testUser = new User(1L, "testuser", "Test User", "USER", "old-token",
                "$2a$10$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234", now, now);
    }

    @Test
    void register_newUser_success() {
        when(userRepository.findByUsername("newuser")).thenReturn(Optional.empty());
        when(userRepository.existsAny()).thenReturn(true);
        when(userRepository.createWithPassword(eq("newuser"), eq("New User"), eq("USER"), anyString()))
                .thenReturn(new User(2L, "newuser", "New User", "USER", "", "hash", now, now));
        when(jwtUtil.generateToken(2L, "newuser", "USER")).thenReturn("jwt-token");
        doNothing().when(userRepository).updateToken(2L, "jwt-token");

        LoginResponse response = authService.register("newuser", "New User", "password123");

        assertEquals(2L, response.userId());
        assertEquals("jwt-token", response.token());
    }

    @Test
    void register_duplicateUsername_throws() {
        when(userRepository.findByUsername("existing")).thenReturn(Optional.of(testUser));

        assertThrows(BusinessException.class, () -> authService.register("existing", "Name", "pass123"));
    }

    @Test
    void login_success() {
        String hash = new BCryptPasswordEncoder().encode("password");
        User userWithHash = new User(1L, "testuser", "Test User", "USER", "old-token", hash, now, now);
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(userWithHash));
        when(redisCacheService.getInt(anyString())).thenReturn(null);
        when(jwtUtil.generateToken(1L, "testuser", "USER")).thenReturn("new-jwt");
        doNothing().when(userRepository).updateToken(1L, "new-jwt");

        LoginResponse response = authService.login("testuser", "password");

        assertEquals("new-jwt", response.token());
        verify(redisCacheService).delete("login:attempts:testuser");
    }

    @Test
    void login_wrongPassword_throws() {
        String hash = new BCryptPasswordEncoder().encode("password");
        User userWithHash = new User(1L, "testuser", "Test User", "USER", "old-token", hash, now, now);
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(userWithHash));
        when(redisCacheService.getInt(anyString())).thenReturn(null);

        assertThrows(BusinessException.class, () -> authService.login("testuser", "wrongpassword"));
    }

    @Test
    void login_rateLimited_throws() {
        when(redisCacheService.getInt("login:attempts:attacker")).thenReturn(5);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login("attacker", "pass"));
        assertTrue(ex.getMessage().contains("频繁"));
    }

    @Test
    void me_userExists_returnsInfo() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));

        UserInfo info = authService.me(1L);

        assertEquals("testuser", info.username());
        assertEquals("Test User", info.displayName());
    }

    @Test
    void me_userNotFound_throws() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> authService.me(99L));
    }

    @Test
    void updateRole_invalidRole_throws() {
        assertThrows(BusinessException.class, () -> authService.updateRole(1L, "INVALID"));
    }

    @Test
    void updateRole_validRole_success() {
        authService.updateRole(1L, "ADMIN");
        verify(userRepository).updateRole(1L, "ADMIN");
    }
}
