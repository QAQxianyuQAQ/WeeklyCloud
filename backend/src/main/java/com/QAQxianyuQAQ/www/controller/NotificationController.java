package com.QAQxianyuQAQ.www.controller;

import com.QAQxianyuQAQ.www.common.response.ApiResponse;
import com.QAQxianyuQAQ.www.service.NotificationService;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@Validated
public class NotificationController {
    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(@AuthenticationPrincipal CurrentUser user,
                                                 @RequestParam(defaultValue = "false") boolean unreadOnly,
                                                 @RequestParam(required = false) @Size(max = 500) String cursor,
                                                 @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return ApiResponse.ok(service.list(user, unreadOnly, cursor, limit));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Object>> unreadCount(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(Map.of("unreadCount", service.unreadCount(user)));
    }

    @PutMapping("/{notificationId}/read")
    public ApiResponse<Void> markRead(@AuthenticationPrincipal CurrentUser user,
                                      @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String notificationId) {
        service.markRead(user, Long.parseLong(notificationId));
        return ApiResponse.empty();
    }

    @PutMapping("/read-all")
    public ApiResponse<Void> markAllRead(@AuthenticationPrincipal CurrentUser user) {
        service.markAllRead(user);
        return ApiResponse.empty();
    }
}
