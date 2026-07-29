package com.QAQxianyuQAQ.www.controller;

import com.QAQxianyuQAQ.www.common.response.ApiResponse;
import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.dto.AdminRequests;
import com.QAQxianyuQAQ.www.dto.SystemSettings;
import com.QAQxianyuQAQ.www.service.GovernanceService;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Validated
public class GovernanceController {
    private static final String ID = "^[1-9][0-9]*$";
    private final GovernanceService service;

    public GovernanceController(GovernanceService service) {
        this.service = service;
    }

    @PutMapping("/reports/{reportId}/pin")
    public ApiResponse<Map<String, Object>> pin(@AuthenticationPrincipal CurrentUser user,
                                                 @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.setPinned(user, Long.parseLong(reportId), true));
    }

    @DeleteMapping("/reports/{reportId}/pin")
    public ApiResponse<Map<String, Object>> unpin(@AuthenticationPrincipal CurrentUser user,
                                                   @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.setPinned(user, Long.parseLong(reportId), false));
    }

    @PutMapping("/reports/{reportId}/feature")
    public ApiResponse<Map<String, Object>> feature(@AuthenticationPrincipal CurrentUser user,
                                                     @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.setFeatured(user, Long.parseLong(reportId), true));
    }

    @DeleteMapping("/reports/{reportId}/feature")
    public ApiResponse<Map<String, Object>> unfeature(@AuthenticationPrincipal CurrentUser user,
                                                       @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.setFeatured(user, Long.parseLong(reportId), false));
    }

    @GetMapping("/admin/users")
    public ApiResponse<PageData<Map<String, Object>>> users(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) AdminRequests.Role role,
            @RequestParam(required = false) AdminRequests.Status status,
            @RequestParam(required = false) @Size(max = 50) String q,
            @RequestParam(required = false) @Size(max = 500) String cursor,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return ApiResponse.ok(service.users(user, departmentId, role == null ? null : role.name(),
                status == null ? null : status.name(), q, cursor, limit));
    }

    @PatchMapping("/admin/users/{userId}")
    public ApiResponse<Map<String, Object>> updateUser(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = ID) String userId,
            @Valid @RequestBody AdminRequests.UpdateUser request) {
        return ApiResponse.ok(service.updateUser(user, Long.parseLong(userId), request));
    }

    @GetMapping("/admin/settings")
    public ApiResponse<SystemSettings> settings(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(service.settings(user));
    }

    @PatchMapping("/admin/settings")
    public ApiResponse<SystemSettings> updateSettings(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody AdminRequests.UpdateSettings request) {
        return ApiResponse.ok(service.updateSettings(user, request));
    }
}
