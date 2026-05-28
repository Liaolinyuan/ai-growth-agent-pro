package cn.example.growthagent.service;

import cn.example.growthagent.config.KnowledgeConfig;
import cn.example.growthagent.dto.KnowledgeDocResponse;
import cn.example.growthagent.dto.KnowledgeSearchResult;
import cn.example.growthagent.entity.KnowledgeDocument;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.gateway.EmbeddingGateway;
import cn.example.growthagent.repository.KnowledgeRepository;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class KnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("txt", "md", "pdf", "docx");

    private final KnowledgeRepository knowledgeRepository;
    private final EmbeddingGateway embeddingGateway;
    private final KnowledgeConfig knowledgeConfig;
    private final FileStorageService fileStorageService;

    public KnowledgeService(KnowledgeRepository knowledgeRepository, EmbeddingGateway embeddingGateway, KnowledgeConfig knowledgeConfig, FileStorageService fileStorageService) {
        this.knowledgeRepository = knowledgeRepository;
        this.embeddingGateway = embeddingGateway;
        this.knowledgeConfig = knowledgeConfig;
        this.fileStorageService = fileStorageService;
    }

    @Transactional
    public KnowledgeDocResponse createDocument(Long userId, String title, String content) {
        List<String> chunks = chunkText(content);
        List<float[]> embeddings = embeddingGateway.embed(chunks);

        KnowledgeDocument doc = knowledgeRepository.createDocument(userId, title, "manual", null, content, chunks.size(), null);
        knowledgeRepository.insertChunks(doc.id(), userId, chunks, embeddings);

        return toResponse(doc);
    }

    @Transactional
    public KnowledgeDocResponse uploadFile(Long userId, String title, MultipartFile file) throws IOException {
        String ext = getExtension(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BusinessException("不支持的文件类型: " + ext + "，仅支持: " + ALLOWED_EXTENSIONS);
        }

        // 存储原始文件到磁盘
        String filePath = fileStorageService.store(file.getBytes(), file.getOriginalFilename());

        String content = extractContent(file, ext);
        List<String> chunks = chunkText(content);
        List<float[]> embeddings = embeddingGateway.embed(chunks);

        KnowledgeDocument doc = knowledgeRepository.createDocument(userId, title, "file", file.getOriginalFilename(), content, chunks.size(), filePath);
        knowledgeRepository.insertChunks(doc.id(), userId, chunks, embeddings);

        return toResponse(doc);
    }

    public List<KnowledgeDocResponse> listDocuments(Long userId, boolean isAdmin) {
        List<KnowledgeDocument> docs = isAdmin ? knowledgeRepository.findAllDocuments() : knowledgeRepository.findDocumentsByUser(userId);
        return docs.stream().map(this::toResponse).toList();
    }

    public KnowledgeDocResponse getDocument(Long docId, Long userId, boolean isAdmin) {
        KnowledgeDocument doc = knowledgeRepository.findDocumentById(docId)
                .orElseThrow(() -> BusinessException.notFound("文档不存在"));
        if (!isAdmin && !doc.userId().equals(userId)) {
            throw BusinessException.forbidden("无权访问该文档");
        }
        return toResponse(doc);
    }

    @Transactional
    public void deleteDocument(Long docId, Long userId, boolean isAdmin) {
        KnowledgeDocument doc = knowledgeRepository.findDocumentById(docId)
                .orElseThrow(() -> BusinessException.notFound("文档不存在"));
        if (!isAdmin && !doc.userId().equals(userId)) {
            throw BusinessException.forbidden("无权删除该文档");
        }
        // 删除磁盘文件
        fileStorageService.delete(doc.filePath());
        knowledgeRepository.deleteDocument(docId);
    }

    public byte[] downloadFile(Long docId, Long userId, boolean isAdmin) throws IOException {
        KnowledgeDocument doc = knowledgeRepository.findDocumentById(docId)
                .orElseThrow(() -> BusinessException.notFound("文档不存在"));
        if (!isAdmin && !doc.userId().equals(userId)) {
            throw BusinessException.forbidden("无权访问该文档");
        }
        if (doc.filePath() == null || doc.filePath().isBlank()) {
            throw new BusinessException("该文档没有关联的原始文件");
        }
        return fileStorageService.load(doc.filePath());
    }

    public String getFileName(Long docId) {
        KnowledgeDocument doc = knowledgeRepository.findDocumentById(docId)
                .orElseThrow(() -> BusinessException.notFound("文档不存在"));
        return doc.fileName();
    }

    public List<KnowledgeSearchResult> search(Long userId, String query, boolean isAdmin) {
        // 尝试向量检索
        List<float[]> queryEmbeddings = embeddingGateway.embed(List.of(query));
        if (!queryEmbeddings.isEmpty()) {
            List<KnowledgeSearchResult> results = knowledgeRepository.searchByVector(
                    userId, queryEmbeddings.getFirst(), knowledgeConfig.getSearchTopK());
            if (!results.isEmpty()) {
                return results;
            }
        }

        // 降级到关键词检索
        log.info("向量检索无结果，降级为关键词检索");
        return knowledgeRepository.searchByKeyword(userId, query, knowledgeConfig.getSearchTopK());
    }

    public String buildKnowledgeContext(Long userId, String query) {
        List<KnowledgeSearchResult> results = search(userId, query, false);
        if (results.isEmpty()) return "";

        StringBuilder sb = new StringBuilder("以下是从知识库中检索到的相关内容：\n\n");
        for (KnowledgeSearchResult r : results) {
            sb.append("【文档: %s, 片段 #%d, 相关度: %.2f】\n%s\n\n".formatted(r.title(), r.chunkNo(), r.score(), r.content()));
        }
        return sb.toString();
    }

    private List<String> chunkText(String text) {
        List<String> chunks = new ArrayList<>();
        int size = knowledgeConfig.getChunkSize();
        int overlap = knowledgeConfig.getChunkOverlap();
        if (size <= 0) {
            throw BusinessException.badRequest("知识库分块大小必须大于 0");
        }
        if (overlap < 0 || overlap >= size) {
            overlap = 0;
        }
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(start + size, text.length());
            chunks.add(text.substring(start, end));
            if (end >= text.length()) {
                break;
            }
            start = end - overlap;
            if (start < 0) start = 0;
        }
        return chunks;
    }

    private String extractContent(MultipartFile file, String ext) throws IOException {
        return switch (ext) {
            case "txt", "md" -> new String(file.getBytes());
            case "pdf" -> extractPdf(file);
            case "docx" -> extractDocx(file);
            default -> throw new BusinessException("不支持的文件类型");
        };
    }

    private String extractPdf(MultipartFile file) throws IOException {
        try (var doc = Loader.loadPDF(file.getBytes())) {
            return new PDFTextStripper().getText(doc);
        }
    }

    private String extractDocx(MultipartFile file) throws IOException {
        try (var doc = new XWPFDocument(file.getInputStream())) {
            StringBuilder sb = new StringBuilder();
            for (XWPFParagraph p : doc.getParagraphs()) {
                sb.append(p.getText()).append("\n");
            }
            return sb.toString();
        }
    }

    private String getExtension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot + 1).toLowerCase() : "";
    }

    private KnowledgeDocResponse toResponse(KnowledgeDocument doc) {
        return new KnowledgeDocResponse(doc.id(), doc.userId(), doc.title(), doc.sourceType(), doc.fileName(), doc.chunkCount(), doc.createdAt());
    }
}
