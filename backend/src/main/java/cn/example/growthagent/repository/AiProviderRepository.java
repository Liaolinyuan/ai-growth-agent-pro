package cn.example.growthagent.repository;

import cn.example.growthagent.entity.AiProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class AiProviderRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<AiProvider> rowMapper = (rs, rowNum) -> new AiProvider(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("provider_type"),
            rs.getString("base_url"),
            rs.getString("api_key"),
            rs.getString("chat_model"),
            rs.getString("embedding_model"),
            rs.getInt("embedding_dimensions"),
            rs.getDouble("temperature"),
            rs.getInt("timeout_seconds"),
            rs.getBoolean("is_active"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime()
    );

    public AiProviderRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<AiProvider> findAll() {
        return jdbc.query("SELECT * FROM ai_providers ORDER BY created_at DESC", rowMapper);
    }

    public Optional<AiProvider> findById(Long id) {
        List<AiProvider> list = jdbc.query("SELECT * FROM ai_providers WHERE id = ?", rowMapper, id);
        return list.stream().findFirst();
    }

    public Optional<AiProvider> findActive() {
        List<AiProvider> list = jdbc.query("SELECT * FROM ai_providers WHERE is_active = TRUE LIMIT 1", rowMapper);
        return list.stream().findFirst();
    }

    public AiProvider create(String name, String providerType, String baseUrl, String apiKey,
                             String chatModel, String embeddingModel, int embeddingDimensions,
                             double temperature, int timeoutSeconds) {
        jdbc.update("""
                INSERT INTO ai_providers (name, provider_type, base_url, api_key, chat_model,
                    embedding_model, embedding_dimensions, temperature, timeout_seconds)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, name, providerType, baseUrl, apiKey, chatModel,
                embeddingModel, embeddingDimensions, temperature, timeoutSeconds);
        return jdbc.query("SELECT * FROM ai_providers WHERE name = ? ORDER BY created_at DESC LIMIT 1",
                rowMapper, name).getFirst();
    }

    public void update(Long id, String name, String providerType, String baseUrl, String apiKey,
                       String chatModel, String embeddingModel, int embeddingDimensions,
                       double temperature, int timeoutSeconds) {
        jdbc.update("""
                UPDATE ai_providers SET name = ?, provider_type = ?, base_url = ?, api_key = ?,
                    chat_model = ?, embedding_model = ?, embedding_dimensions = ?,
                    temperature = ?, timeout_seconds = ?, updated_at = NOW()
                WHERE id = ?
                """, name, providerType, baseUrl, apiKey, chatModel,
                embeddingModel, embeddingDimensions, temperature, timeoutSeconds, id);
    }

    public void delete(Long id) {
        jdbc.update("DELETE FROM ai_providers WHERE id = ?", id);
    }

    public void deactivateAll() {
        jdbc.update("UPDATE ai_providers SET is_active = FALSE, updated_at = NOW()");
    }

    public void activate(Long id) {
        deactivateAll();
        jdbc.update("UPDATE ai_providers SET is_active = TRUE, updated_at = NOW() WHERE id = ?", id);
    }
}
