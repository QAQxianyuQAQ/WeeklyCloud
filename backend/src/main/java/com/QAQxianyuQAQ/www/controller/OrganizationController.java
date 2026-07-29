package com.QAQxianyuQAQ.www.controller;

import com.QAQxianyuQAQ.www.common.response.ApiResponse;
import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.dto.ProfileUpdateRequest;
import com.QAQxianyuQAQ.www.service.OrganizationService;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Validated
public class OrganizationController {
    private final OrganizationService service;

    public OrganizationController(OrganizationService service) {
        this.service = service;
    }

    @GetMapping("/departments")
    public ApiResponse<List<Map<String, Object>>> departments() {
        return ApiResponse.ok(service.departments());
    }

    @GetMapping("/members")
    public ApiResponse<PageData<Map<String, Object>>> members(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) @Size(max = 30) String q,
            @RequestParam(required = false) @Size(max = 500) String cursor,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return ApiResponse.ok(service.members(user, departmentId, q, cursor, limit));
    }

    @GetMapping("/me/profile")
    public ApiResponse<Map<String, Object>> profile(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(service.profile(user));
    }

    @PatchMapping("/me/profile")
    public ApiResponse<Map<String, Object>> updateProfile(@AuthenticationPrincipal CurrentUser user,
                                                           @Valid @RequestBody ProfileUpdateRequest request) {
        return ApiResponse.ok(service.updateProfile(user, request));
    }
}
