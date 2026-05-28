package cn.example.growthagent.repository;

import cn.example.growthagent.dto.KnowledgeSearchResult;
import cn.example.growthagent.entity.KnowledgeChunk;
import cn.example.growthagent.entity.KnowledgeDocument;
import com.pgvector.PGvector;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class KnowledgeRepository {

    private final JdbcTemplate jdbc;

    private final RowMapper<KnowledgeDocument> docMapper = (rs, rowNum) -> new KnowledgeDocument(
            rs.getLong("id"),
            rs.getLong("user_id"),
            rs.getString("title"),
            rs.getString("source_type"),
            rs.getString("file_name"),
            rs.getString("content"),
            rs.getInt("chunk_count"),
            rs.getString("file_path"),
            rs.getTimestamp("created_at").toLocalDateTime(),
            rs.getTimestamp("updated_at").toLocalDateTime()
    );

    public KnowledgeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public KnowledgeDocument createDocument(Long userId, String title, String sourceType, String fileName, String content, int chunkCount, String filePath) {
        jdbc.update("""
                INSERT INTO knowledge_documents (user_id, title, source_type, file_name, content, chunk_count, file_path)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, userId, title, sourceType, fileName, content, chunkCount, filePath);
        return jdbc.query("SELECT * FROM knowledge_documents WHERE user_id = ? ORDER BY created_at DESC LIMIT 1",
                docMapper, userId).getFirst();
    }

    public Optional<KnowledgeDocument> findDocumentById(Long docId) {
        List<KnowledgeDocument> list = jdbc.query("SELECT * FROM knowledge_documents WHERE id = ?", docMapper, docId);
        return list.stream().findFirst();
    }

    public List<KnowledgeDocument> findDocumentsByUser(Long userId) {
        return jdbc.query("SELECT * FROM knowledge_documents WHERE user_id = ? ORDER BY created_at DESC", docMapper, userId);
    }

    public List<KnowledgeDocument> findAllDocuments() {
        return jdbc.query("SELECT * FROM knowledge_documents ORDER BY created_at DESC", docMapper);
    }

    public void deleteDocument(Long docId) {
        jdbc.update("DELETE FROM knowledge_documents WHERE id = ?", docId);
    }

    public void insertChunks(Long documentId, Long userId, List<String> chunks, List<float[]> embeddings) {
        String sql = "INSERT INTO knowledge_chunks (document_id, user_id, chunk_no, content, embedding) VALUES (?, ?, ?, ?, ?)";
        for (int i = 0; i < chunks.size(); i++) {
            PGvector vector = new PGvector(embeddings.get(i));
            jdbc.update(sql, documentId, userId, i, chunks.get(i), vector);
        }
    }

    /**
     * 向量相似度检索
     */
    public List<KnowledgeSearchResult> searchByVector(Long userId, float[] queryEmbedding, int topK) {
        try {
            PGvector vector = new PGvector(queryEmbedding);
            String sql = """
                    SELECT kc.document_id, kd.title, kc.chunk_no, kc.content,
                           1 - (kc.embedding <=> ?) AS score
                    FROM knowledge_chunks kc
                    JOIN knowledge_documents kd ON kc.document_id = kd.id
                    WHERE kc.user_id = ?
                    ORDER BY kc.embedding <=> ?
                    LIMIT ?
                    """;
            return jdbc.query(sql, (rs, rowNum) -> new KnowledgeSearchResult(
                    rs.getLong("document_id"),
                    rs.getString("title"),
                    rs.getInt("chunk_no"),
                    rs.getString("content"),
                    rs.getDouble("score")
            ), vector, userId, vector, topK);
        } catch (Exception e) {
            // 降级为空列表，由上层决定是否使用关键词检索
            return List.of();
        }
    }

    /**
     * 关键词降级检索
     */
    public List<KnowledgeSearchResult> searchByKeyword(Long userId, String keyword, int topK) {
        String sql = """
                SELECT kc.document_id, kd.title, kc.chunk_no, kc.content, 0.5 AS score
                FROM knowledge_chunks kc
                JOIN knowledge_documents kd ON kc.document_id = kd.id
                WHERE kc.user_id = ? AND kc.content ILIKE ?
                ORDER BY kc.created_at DESC
                LIMIT ?
                """;
        return jdbc.query(sql, (rs, rowNum) -> new KnowledgeSearchResult(
                rs.getLong("document_id"),
                rs.getString("title"),
                rs.getInt("chunk_no"),
                rs.getString("content"),
                rs.getDouble("score")
        ), userId, "%" + keyword + "%", topK);
    }

    public List<KnowledgeChunk> findChunksByDocument(Long documentId) {
        return jdbc.query("SELECT * FROM knowledge_chunks WHERE document_id = ? ORDER BY chunk_no",
                (rs, rowNum) -> new KnowledgeChunk(
                        rs.getLong("id"),
                        rs.getLong("document_id"),
                        rs.getLong("user_id"),
                        rs.getInt("chunk_no"),
                        rs.getString("content"),
                        null,
                        rs.getTimestamp("created_at").toLocalDateTime()
                ), documentId);
    }

    public long countDocuments() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_documents", Long.class);
        return count != null ? count : 0;
    }

    public long countDocumentsByUser(Long userId) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_documents WHERE user_id = ?", Long.class, userId);
        return count != null ? count : 0;
    }
}
