package cn.example.growthagent.repository;

import cn.example.growthagent.entity.AuditLog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AuditLogRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<AuditLog> mapper = (rs, rowNum) -> new AuditLog(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("username"),
            rs.getString("action"),
            rs.getString("target_type"),
            rs.getObject("target_id") != null ? rs.getLong("target_id") : null,
            rs.getString("detail"),
            rs.getString("ip_address"),
            rs.getTimestamp("created_at").toLocalDateTime()
    );

    public AuditLogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void save(Long userId, String username, String action, String targetType, Long targetId, String detail, String ipAddress) {
        jdbc.update("INSERT INTO audit_logs (user_id, username, action, target_type, target_id, detail, ip_address) VALUES (?, ?, ?, ?, ?, ?, ?)",
                userId, username, action, targetType, targetId, detail, ipAddress);
    }

    public List<AuditLog> findByUser(Long userId, int limit) {
        return jdbc.query("SELECT * FROM audit_logs WHERE user_id = ? ORDER BY created_at DESC LIMIT ?",
                mapper, userId, limit);
    }

    public List<AuditLog> findAll(int limit) {
        return jdbc.query("SELECT * FROM audit_logs ORDER BY created_at DESC LIMIT ?", mapper, limit);
    }
}
