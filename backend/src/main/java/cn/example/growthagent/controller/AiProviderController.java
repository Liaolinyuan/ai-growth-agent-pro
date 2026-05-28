package cn.example.growthagent.controller;

import cn.example.growthagent.dto.AiProviderRequest;
import cn.example.growthagent.dto.AiProviderResponse;
import cn.example.growthagent.dto.AiProviderTestResponse;
import cn.example.growthagent.dto.ApiResponse;
import cn.example.growthagent.entity.AiProvider;
import cn.example.growthagent.service.AiProviderService;
import cn.example.growthagent.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/ai-providers")
public class AiProviderController {

    private final AiProviderService aiProviderService;
    private final CurrentUserService currentUserService;

    public AiProviderController(AiProviderService aiProviderService, CurrentUserService currentUserService) {
        this.aiProviderService = aiProviderService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public ApiResponse<List<AiProviderResponse>> list() {
        currentUserService.requireAdmin();
        return ApiResponse.success(aiProviderService.listAll());
    }

    @GetMapping("/active")
    public ApiResponse<AiProviderResponse> getActive() {
        return ApiResponse.success(AiProviderResponse.from(aiProviderService.getActive()));
    }

    @PostMapping
    public ApiResponse<AiProvider> create(@Valid @RequestBody AiProviderRequest request) {
        currentUserService.requireAdmin();
        return ApiResponse.success(aiProviderService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AiProvider> update(@PathVariable Long id, @Valid @RequestBody AiProviderRequest request) {
        currentUserService.requireAdmin();
        return ApiResponse.success(aiProviderService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        currentUserService.requireAdmin();
        aiProviderService.delete(id);
        return ApiResponse.success();
    }

    @PostMapping("/{id}/activate")
    public ApiResponse<Void> activate(@PathVariable Long id) {
        currentUserService.requireAdmin();
        aiProviderService.activate(id);
        return ApiResponse.success();
    }

    @PostMapping("/{id}/test")
    public ApiResponse<AiProviderTestResponse> testConnection(@PathVariable Long id) {
        currentUserService.requireAdmin();
        return ApiResponse.success(aiProviderService.testConnection(id));
    }
}
