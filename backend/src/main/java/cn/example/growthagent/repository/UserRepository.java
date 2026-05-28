package cn.example.growthagent.repository;

import cn.example.growthagent.entity.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<User> rowMapper = (rs, rowNum) -> new User(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("display_name"),
            rs.getString("role"),
            rs.getString("token"),
            rs.getString("password_hash"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime()
    );

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<User> findByToken(String token) {
        List<User> list = jdbc.query("SELECT * FROM users WHERE token = ?", rowMapper, token);
        return list.stream().findFirst();
    }

    public Optional<User> findByUsername(String username) {
        List<User> list = jdbc.query("SELECT * FROM users WHERE username = ?", rowMapper, username);
        return list.stream().findFirst();
    }

    public Optional<User> findById(Long id) {
        List<User> list = jdbc.query("SELECT * FROM users WHERE id = ?", rowMapper, id);
        return list.stream().findFirst();
    }

    public User create(String username, String displayName, String role, String token) {
        jdbc.update("""
                INSERT INTO users (username, display_name, role, token)
                VALUES (?, ?, ?, ?)
                """, username, displayName, role, token);
        return findByUsername(username).orElseThrow();
    }

    public User createWithPassword(String username, String displayName, String role, String passwordHash) {
        String placeholderToken = java.util.UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO users (username, display_name, role, token, password_hash)
                VALUES (?, ?, ?, ?, ?)
                """, username, displayName, role, placeholderToken, passwordHash);
        return findByUsername(username).orElseThrow();
    }

    public void updateToken(Long userId, String token) {
        jdbc.update("UPDATE users SET token = ?, updated_at = NOW() WHERE id = ?", token, userId);
    }

    public void updateRole(Long userId, String role) {
        jdbc.update("UPDATE users SET role = ?, updated_at = NOW() WHERE id = ?", role, userId);
    }

    public List<User> findAll() {
        return jdbc.query("SELECT * FROM users ORDER BY created_at DESC", rowMapper);
    }

    public boolean existsAny() {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        return count != null && count > 0;
    }
}
