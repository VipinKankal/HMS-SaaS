package com.hms.modules.auth.controller;

import com.hms.common.response.ApiResponse;
import com.hms.common.web.RequestIdFilter;
import com.hms.modules.auth.dto.request.MeProfilePhotoRequest;
import com.hms.modules.auth.dto.request.MeProfileRequest;
import com.hms.modules.auth.dto.response.MeProfileResponse;
import com.hms.modules.auth.service.MeProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/me/profile")
public class MeProfileController {

    private final MeProfileService service;

    public MeProfileController(MeProfileService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<MeProfileResponse>> get(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        return ResponseEntity.ok(ApiResponse.success(service.getProfile(), "Current profile retrieved", requestId));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<MeProfileResponse>> update(
            @Valid @RequestBody MeProfileRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        MeProfileResponse profile = service.updateProfile(request);
        String message = request.email().equalsIgnoreCase(profile.email())
                ? "Current profile updated"
                : "Profile updated. Verify the new email address to complete the change.";
        return ResponseEntity.ok(ApiResponse.success(profile, message, requestId));
    }

    @GetMapping("/photo")
    public ResponseEntity<byte[]> photo() {
        MeProfileService.ProfilePhoto photo = service.profilePhoto();
        MediaType contentType = MediaType.parseMediaType(photo.mimeType());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .contentType(contentType)
                .body(photo.content());
    }

    @PutMapping("/photo")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> uploadPhoto(
            @Valid @RequestBody MeProfilePhotoRequest request,
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.uploadPhoto(request);
        return ResponseEntity.ok(ApiResponse.success(Map.of("available", true),
                "Profile photo updated", requestId));
    }

    @DeleteMapping("/photo")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> removePhoto(
            @RequestAttribute(name = RequestIdFilter.REQUEST_ATTRIBUTE, required = false) String requestId) {
        service.removePhoto();
        return ResponseEntity.ok(ApiResponse.success(Map.of("available", false),
                "Profile photo removed", requestId));
    }
}
