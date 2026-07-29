package com.QAQxianyuQAQ.www.controller;

import com.QAQxianyuQAQ.www.service.AnalyticsService;
import com.QAQxianyuQAQ.www.common.response.ApiResponse;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@Validated
public class AnalyticsController {
    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) {
        this.service = service;
    }

    @GetMapping("/departments/{departmentId}")
    public ApiResponse<Map<String, Object>> department(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String departmentId,
            @RequestParam @Min(2020) @Max(2100) int weekYear,
            @RequestParam @Min(1) @Max(53) int weekNo) {
        return ApiResponse.ok(service.department(user, Long.parseLong(departmentId), weekYear, weekNo));
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> personal(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.ok(service.personal(user, from, to));
    }
}
