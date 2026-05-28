package cn.example.growthagent.repository;

import cn.example.growthagent.entity.AgentStep;
import cn.example.growthagent.entity.AgentTask;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.util.List;
import java.util.Optional;

@Repository
public class AgentRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<AgentTask> taskMapper = (rs, rowNum) -> new AgentTask(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("goal"),
            rs.getString("background"),
            rs.getString("deadline"),
            rs.getBoolean("use_knowledge"),
            rs.getString("output_language"),
            rs.getString("status"),
            rs.getString("summary"),
            rs.getString("report"),
            rs.getString("error_message"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime()
    );

    private final RowMapper<AgentStep> stepMapper = (rs, rowNum) -> new AgentStep(
            rs.getLong("id"),
            rs.getLong("task_id"),
            rs.getInt("step_no"),
            rs.getString("thought"),
            rs.getString("action"),
            rs.getString("action_input"),
            rs.getString("observation"),
            rs.getTimestamp("created_at").toLocalDateTime()
    );

    public AgentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Long createTask(Long userId, String goal, String background, String deadline, boolean useKnowledge, String outputLanguage) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO agent_tasks (user_id, goal, background, deadline, use_knowledge, output_language) VALUES (?, ?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setLong(1, userId);
            ps.setString(2, goal);
            ps.setString(3, background);
            ps.setString(4, deadline);
            ps.setBoolean(5, useKnowledge);
            ps.setString(6, outputLanguage);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    public Optional<AgentTask> findTaskById(Long taskId) {
        List<AgentTask> list = jdbc.query("SELECT * FROM agent_tasks WHERE id = ?", taskMapper, taskId);
        return list.stream().findFirst();
    }

    public List<AgentTask> findTasksByUser(Long userId, String status, int offset, int limit) {
        if (status != null && !status.isBlank()) {
            return jdbc.query("SELECT * FROM agent_tasks WHERE user_id = ? AND status = ? ORDER BY created_at DESC LIMIT ? OFFSET ?",
                    taskMapper, userId, status, limit, offset);
        }
        return jdbc.query("SELECT * FROM agent_tasks WHERE user_id = ? ORDER BY created_at DESC LIMIT ? OFFSET ?",
                taskMapper, userId, limit, offset);
    }

    public List<AgentTask> findAllTasks(String status, int offset, int limit) {
        if (status != null && !status.isBlank()) {
            return jdbc.query("SELECT * FROM agent_tasks WHERE status = ? ORDER BY created_at DESC LIMIT ? OFFSET ?",
                    taskMapper, status, limit, offset);
        }
        return jdbc.query("SELECT * FROM agent_tasks ORDER BY created_at DESC LIMIT ? OFFSET ?",
                taskMapper, limit, offset);
    }

    public void updateTaskStatus(Long taskId, String status) {
        jdbc.update("UPDATE agent_tasks SET status = ?, updated_at = NOW() WHERE id = ?", status, taskId);
    }

    public void updateTaskResult(Long taskId, String status, String summary, String report) {
        jdbc.update("UPDATE agent_tasks SET status = ?, summary = ?, report = ?, updated_at = NOW() WHERE id = ?",
                status, summary, report, taskId);
    }

    public void updateTaskError(Long taskId, String status, String errorMessage) {
        jdbc.update("UPDATE agent_tasks SET status = ?, error_message = ?, updated_at = NOW() WHERE id = ?",
                status, errorMessage, taskId);
    }

    public AgentStep addStep(Long taskId, int stepNo, String thought, String action, String actionInput, String observation) {
        jdbc.update("INSERT INTO agent_steps (task_id, step_no, thought, action, action_input, observation) VALUES (?, ?, ?, ?, ?, ?)",
                taskId, stepNo, thought, action, actionInput, observation);
        return jdbc.query("SELECT * FROM agent_steps WHERE task_id = ? AND step_no = ? ORDER BY created_at DESC LIMIT 1",
                stepMapper, taskId, stepNo).getFirst();
    }

    public List<AgentStep> findStepsByTask(Long taskId) {
        return jdbc.query("SELECT * FROM agent_steps WHERE task_id = ? ORDER BY step_no", stepMapper, taskId);
    }

    public long countTasks(Long userId) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM agent_tasks WHERE user_id = ?", Long.class, userId);
        return count != null ? count : 0;
    }

    public long countAllTasks() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM agent_tasks", Long.class);
        return count != null ? count : 0;
    }

    public long countAllTasksByStatus(String status) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM agent_tasks WHERE status = ?", Long.class, status);
        return count != null ? count : 0;
    }

    public long countTasksByUserAndStatus(Long userId, String status) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM agent_tasks WHERE user_id = ? AND status = ?", Long.class, userId, status);
        return count != null ? count : 0;
    }
}
