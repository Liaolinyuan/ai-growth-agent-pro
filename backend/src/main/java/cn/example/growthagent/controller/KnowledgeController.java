package cn.example.growthagent.controller;

import cn.example.growthagent.aspect.AuditLogAspect.Auditable;
import cn.example.growthagent.dto.*;
import cn.example.growthagent.service.CurrentUserService;
import cn.example.growthagent.service.KnowledgeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;
    private final CurrentUserService currentUserService;

    public KnowledgeController(KnowledgeService knowledgeService, CurrentUserService currentUserService) {
        this.knowledgeService = knowledgeService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/documents")
    public ApiResponse<KnowledgeDocResponse> createDocument(@Valid @RequestBody KnowledgeDocRequest request) {
        return ApiResponse.success(knowledgeService.createDocument(currentUserService.currentUserId(), request.title(), request.content()));
    }

    @PostMapping("/upload")
    public ApiResponse<KnowledgeDocResponse> upload(@RequestParam("title") String title,
                                                     @RequestParam("file") MultipartFile file) throws IOException {
        return ApiResponse.success(knowledgeService.uploadFile(currentUserService.currentUserId(), title, file));
    }

    @GetMapping("/documents")
    public ApiResponse<List<KnowledgeDocResponse>> listDocuments() {
        return ApiResponse.success(knowledgeService.listDocuments(currentUserService.currentUserId(), currentUserService.isAdmin()));
    }

    @GetMapping("/documents/{documentId}")
    public ApiResponse<KnowledgeDocResponse> getDocument(@PathVariable Long documentId) {
        return ApiResponse.success(knowledgeService.getDocument(documentId, currentUserService.currentUserId(), currentUserService.isAdmin()));
    }

    @DeleteMapping("/documents/{documentId}")
    @Auditable(action = "DELETE_DOCUMENT", targetType = "KNOWLEDGE_DOCUMENT")
    public ApiResponse<Void> deleteDocument(@PathVariable Long documentId) {
        knowledgeService.deleteDocument(documentId, currentUserService.currentUserId(), currentUserService.isAdmin());
        return ApiResponse.success();
    }

    @GetMapping("/documents/{documentId}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long documentId) throws IOException {
        byte[] content = knowledgeService.downloadFile(documentId, currentUserService.currentUserId(), currentUserService.isAdmin());
        String fileName = knowledgeService.getFileName(documentId);
        String encodedName = URLEncoder.encode(fileName != null ? fileName : "download", StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encodedName)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(content);
    }

    @PostMapping("/search")
    public ApiResponse<List<KnowledgeSearchResult>> search(@RequestBody KnowledgeSearchRequest request) {
        return ApiResponse.success(knowledgeService.search(currentUserService.currentUserId(), request.query(), currentUserService.isAdmin()));
    }

    record KnowledgeSearchRequest(String query) {}
}
