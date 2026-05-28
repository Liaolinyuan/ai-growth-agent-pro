package cn.example.growthagent.util;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil("TestSecretKeyMustBe32CharsLong!!!", 24);
    }

    @Test
    void generateAndParseToken() {
        String token = jwtUtil.generateToken(1L, "testuser", "USER");
        assertNotNull(token);

        Claims claims = jwtUtil.parseToken(token);
        assertEquals("1", claims.getSubject());
        assertEquals("testuser", claims.get("username"));
        assertEquals("USER", claims.get("role"));
    }

    @Test
    void isValid_validToken_returnsTrue() {
        String token = jwtUtil.generateToken(1L, "testuser", "USER");
        assertTrue(jwtUtil.isValid(token));
    }

    @Test
    void isValid_invalidToken_returnsFalse() {
        assertFalse(jwtUtil.isValid("invalid.token.here"));
    }

    @Test
    void getUserId_extractsCorrectId() {
        String token = jwtUtil.generateToken(42L, "user", "ADMIN");
        assertEquals(42L, jwtUtil.getUserId(token));
    }

    @Test
    void differentUsers_differentTokens() {
        String token1 = jwtUtil.generateToken(1L, "user1", "USER");
        String token2 = jwtUtil.generateToken(2L, "user2", "ADMIN");
        assertNotEquals(token1, token2);
    }
}
