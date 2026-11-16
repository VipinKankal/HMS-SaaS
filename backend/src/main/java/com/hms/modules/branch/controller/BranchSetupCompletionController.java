package com.hms.modules.branch.controller;

import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.hms.modules.branch.service.BranchSetupCompletionService;
import com.hms.common.response.ApiResponse;

@RestController
@RequestMapping("/api/v1/branches/{branchId}/setup")
public class BranchSetupCompletionController {
    public record Completion(@NotBlank @Pattern(regexp="[a-f0-9]{64}") String expectedRevision) {}
    private final BranchSetupCompletionService service;
    public BranchSetupCompletionController(BranchSetupCompletionService service) { this.service=service; }
    @GetMapping
    public ResponseEntity<?> get(@PathVariable UUID branchId) {
        return ResponseEntity.ok(ApiResponse.success(service.get(branchId), "Branch setup evaluated", null));
    }
    @PostMapping("/complete")
    public ResponseEntity<?> complete(@PathVariable UUID branchId, @Valid @RequestBody Completion request,
            @RequestHeader("Idempotency-Key") String key) {
        var result=service.complete(branchId, request.expectedRevision(), key);
        return ResponseEntity.status("SETUP_COMPLETED".equals(result.setupStatus()) ? 200 : 409)
                .body(ApiResponse.success(result, "SETUP_COMPLETED".equals(result.setupStatus())
                        ? "Existing completed setup preserved" : "Setup remains pending: required evidence unavailable", null));
    }
}
