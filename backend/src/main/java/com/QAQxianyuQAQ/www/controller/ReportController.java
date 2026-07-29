package com.QAQxianyuQAQ.www.controller;

import com.QAQxianyuQAQ.www.common.response.ApiResponse;
import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.dto.ReportRequests;
import com.QAQxianyuQAQ.www.service.ReportService;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@Validated
public class ReportController {
    private final ReportService service;

    public ReportController(ReportService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PageData<Map<String, Object>>> list(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) @Min(2020) @Max(2100) Integer weekYear,
            @RequestParam(required = false) @Min(1) @Max(53) Integer weekNo,
            @RequestParam(required = false) @Size(max = 20) String tag,
            @RequestParam(defaultValue = "ALL_VISIBLE") ReportRequests.Scope scope,
            @RequestParam(defaultValue = "LATEST") ReportRequests.Sort sort,
            @RequestParam(defaultValue = "false") boolean featuredOnly,
            @RequestParam(required = false) @Size(max = 500) String cursor,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return ApiResponse.ok(service.list(user, departmentId, weekYear, weekNo, tag, scope, sort,
                featuredOnly, cursor, limit));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> create(
            @AuthenticationPrincipal CurrentUser user, @Valid @RequestBody ReportRequests.Create request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(service.create(user, request)));
    }

    @GetMapping("/{reportId}")
    public ApiResponse<Map<String, Object>> detail(@AuthenticationPrincipal CurrentUser user,
                                                   @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String reportId) {
        return ApiResponse.ok(service.detail(user, Long.parseLong(reportId)));
    }

    @PatchMapping("/{reportId}")
    public ApiResponse<Map<String, Object>> update(@AuthenticationPrincipal CurrentUser user,
                                                   @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String reportId,
                                                   @Valid @RequestBody ReportRequests.Update request) {
        return ApiResponse.ok(service.update(user, Long.parseLong(reportId), request));
    }

    @DeleteMapping("/{reportId}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal CurrentUser user,
                                    @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String reportId) {
        service.delete(user, Long.parseLong(reportId));
        return ApiResponse.empty();
    }

    @PostMapping("/{reportId}/view-events")
    public ResponseEntity<ApiResponse<Map<String, Object>>> recordView(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String reportId,
            @Valid @RequestBody ReportRequests.ViewEvent request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.accepted(
                service.recordView(user, Long.parseLong(reportId), request.trigger())));
    }
}
