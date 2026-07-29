package com.QAQxianyuQAQ.www.controller;

import com.QAQxianyuQAQ.www.common.response.ApiResponse;
import com.QAQxianyuQAQ.www.service.MediaService;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/media")
@Validated
public class MediaController {
    private static final String UUID = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89aAbB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$";
    private final MediaService service;

    public MediaController(MediaService service) {
        this.service = service;
    }

    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<Map<String, Object>>> upload(
            @AuthenticationPrincipal CurrentUser user,
            @RequestHeader(value = "Idempotency-Key", required = false) @Pattern(regexp = UUID) String idempotencyKey,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(201).body(ApiResponse.created(service.upload(user, idempotencyKey, file)));
    }

    @GetMapping("/{mediaId}/content")
    public ResponseEntity<Void> content(@AuthenticationPrincipal CurrentUser user,
                                        @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String mediaId) {
        URI location = service.contentUrl(user, Long.parseLong(mediaId));
        return ResponseEntity.status(302).location(location)
                .cacheControl(CacheControl.noStore().cachePrivate()).build();
    }

    @GetMapping("/{mediaId}/raw")
    public ResponseEntity<byte[]> raw(@AuthenticationPrincipal CurrentUser user,
                                      @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String mediaId) {
        MediaService.LocalContent content = service.localContent(user, Long.parseLong(mediaId));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(content.mimeType()))
                .cacheControl(CacheControl.noStore().cachePrivate()).body(content.bytes());
    }

    @DeleteMapping("/{mediaId}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal CurrentUser user,
                                    @PathVariable @Pattern(regexp = "^[1-9][0-9]*$") String mediaId) {
        service.deleteTemporary(user, Long.parseLong(mediaId));
        return ApiResponse.empty();
    }
}
