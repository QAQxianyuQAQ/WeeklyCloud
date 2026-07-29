package com.QAQxianyuQAQ.www.controller;

import com.QAQxianyuQAQ.www.common.response.ApiResponse;
import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.dto.EngagementRequests;
import com.QAQxianyuQAQ.www.service.EngagementService;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Validated
public class EngagementController {
    private static final String ID = "^[1-9][0-9]*$";
    private static final String UUID = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$";
    private final EngagementService service;

    public EngagementController(EngagementService service) {
        this.service = service;
    }

    @PutMapping("/reports/{reportId}/like")
    public ApiResponse<Map<String, Object>> like(@AuthenticationPrincipal CurrentUser user,
                                                  @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.setLike(user, Long.parseLong(reportId), true));
    }

    @DeleteMapping("/reports/{reportId}/like")
    public ApiResponse<Map<String, Object>> unlike(@AuthenticationPrincipal CurrentUser user,
                                                    @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.setLike(user, Long.parseLong(reportId), false));
    }

    @GetMapping("/reports/{reportId}/likers")
    public ApiResponse<PageData<Map<String, Object>>> likers(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = ID) String reportId,
            @RequestParam(required = false) @Size(max = 500) String cursor,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return ApiResponse.ok(service.likers(user, Long.parseLong(reportId), cursor, limit));
    }

    @GetMapping("/reports/{reportId}/comments")
    public ApiResponse<Map<String, Object>> comments(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = ID) String reportId,
            @RequestParam(required = false) @Size(max = 500) String cursor,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return ApiResponse.ok(service.comments(user, Long.parseLong(reportId), cursor, limit));
    }

    @PostMapping("/reports/{reportId}/comments")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createComment(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = ID) String reportId,
            @RequestHeader(value = "Idempotency-Key", required = false)
            @Pattern(regexp = UUID) String idempotencyKey,
            @Valid @RequestBody EngagementRequests.CreateComment request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                service.createComment(user, Long.parseLong(reportId), idempotencyKey, request)));
    }

    @DeleteMapping("/comments/{commentId}")
    public ApiResponse<Void> deleteComment(@AuthenticationPrincipal CurrentUser user,
                                           @PathVariable @Pattern(regexp = ID) String commentId) {
        service.deleteComment(user, Long.parseLong(commentId));
        return ApiResponse.empty();
    }

    @PutMapping("/reports/{reportId}/favorite")
    public ApiResponse<Map<String, Object>> favorite(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = ID) String reportId,
            @Valid @RequestBody(required = false) EngagementRequests.FavoriteReport request) {
        return ApiResponse.ok(service.favorite(user, Long.parseLong(reportId),
                request == null ? List.of() : request.groupIds()));
    }

    @DeleteMapping("/reports/{reportId}/favorite")
    public ApiResponse<Map<String, Object>> unfavorite(@AuthenticationPrincipal CurrentUser user,
                                                        @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.unfavorite(user, Long.parseLong(reportId)));
    }

    @GetMapping("/favorites")
    public ApiResponse<PageData<Map<String, Object>>> favorites(
            @AuthenticationPrincipal CurrentUser user,
            @RequestParam(required = false) Long groupId,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) @Size(max = 500) String cursor,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return ApiResponse.ok(service.favorites(user, groupId, q, cursor, limit));
    }

    @GetMapping("/favorite-groups")
    public ApiResponse<List<Map<String, Object>>> groups(@AuthenticationPrincipal CurrentUser user) {
        return ApiResponse.ok(service.groups(user));
    }

    @PostMapping("/favorite-groups")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createGroup(
            @AuthenticationPrincipal CurrentUser user,
            @Valid @RequestBody EngagementRequests.FavoriteGroup request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.created(service.createGroup(user, request.name())));
    }

    @PatchMapping("/favorite-groups/{groupId}")
    public ApiResponse<Map<String, Object>> updateGroup(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = ID) String groupId,
            @Valid @RequestBody EngagementRequests.FavoriteGroup request) {
        return ApiResponse.ok(service.updateGroup(user, Long.parseLong(groupId), request.name()));
    }

    @DeleteMapping("/favorite-groups/{groupId}")
    public ApiResponse<Void> deleteGroup(@AuthenticationPrincipal CurrentUser user,
                                         @PathVariable @Pattern(regexp = ID) String groupId) {
        service.deleteGroup(user, Long.parseLong(groupId));
        return ApiResponse.empty();
    }

    @PutMapping("/favorite-groups/{groupId}/reports/{reportId}")
    public ApiResponse<Map<String, Object>> addToGroup(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = ID) String groupId,
            @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.setGroupMembership(user, Long.parseLong(groupId),
                Long.parseLong(reportId), true));
    }

    @DeleteMapping("/favorite-groups/{groupId}/reports/{reportId}")
    public ApiResponse<Map<String, Object>> removeFromGroup(
            @AuthenticationPrincipal CurrentUser user,
            @PathVariable @Pattern(regexp = ID) String groupId,
            @PathVariable @Pattern(regexp = ID) String reportId) {
        return ApiResponse.ok(service.setGroupMembership(user, Long.parseLong(groupId),
                Long.parseLong(reportId), false));
    }
}
