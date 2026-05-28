package cn.example.growthagent.repository;

import cn.example.growthagent.entity.Conversation;
import cn.example.growthagent.entity.ConversationMessage;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ConversationRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<Conversation> convMapper = (rs, rowNum) -> new Conversation(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("title"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime()
    );

    private final RowMapper<ConversationMessage> msgMapper = (rs, rowNum) -> new ConversationMessage(
            rs.getLong("id"),
            rs.getLong("conversation_id"),
            rs.getString("role"),
            rs.getString("content"),
            rs.getTimestamp("created_at").toLocalDateTime()
    );

    public ConversationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Conversation createConversation(Long userId, String title) {
        jdbc.update("INSERT INTO conversations (user_id, title) VALUES (?, ?)", userId, title);
        return jdbc.query("SELECT * FROM conversations WHERE user_id = ? ORDER BY created_at DESC LIMIT 1",
                convMapper, userId).getFirst();
    }

    public Optional<Conversation> findById(Long id) {
        List<Conversation> list = jdbc.query("SELECT * FROM conversations WHERE id = ?", convMapper, id);
        return list.stream().findFirst();
    }

    public ConversationMessage addMessage(Long conversationId, String role, String content) {
        jdbc.update("INSERT INTO conversation_messages (conversation_id, role, content) VALUES (?, ?, ?)",
                conversationId, role, content);
        return jdbc.query("SELECT * FROM conversation_messages WHERE conversation_id = ? ORDER BY created_at DESC LIMIT 1",
                msgMapper, conversationId).getFirst();
    }

    public List<ConversationMessage> findRecentMessages(Long conversationId, int limit) {
        return jdbc.query("""
                SELECT * FROM (
                    SELECT * FROM conversation_messages WHERE conversation_id = ? ORDER BY created_at DESC LIMIT ?
                ) sub ORDER BY created_at ASC
                """, msgMapper, conversationId, limit);
    }

    public List<Conversation> findByUser(Long userId) {
        return jdbc.query("SELECT * FROM conversations WHERE user_id = ? ORDER BY updated_at DESC", convMapper, userId);
    }

    public List<ConversationMessage> findMessages(Long conversationId) {
        return jdbc.query("SELECT * FROM conversation_messages WHERE conversation_id = ? ORDER BY created_at ASC",
                msgMapper, conversationId);
    }

    public void updateTitle(Long id, String title) {
        jdbc.update("UPDATE conversations SET title = ?, updated_at = NOW() WHERE id = ?", title, id);
    }

    public void deleteConversation(Long id) {
        jdbc.update("DELETE FROM conversations WHERE id = ?", id);
    }
}
