package com.QAQxianyuQAQ.www.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class EngagementRequests {
    private EngagementRequests() {}

    public record CreateComment(
            @Pattern(regexp = "^[1-9][0-9]*$") String parentId,
            @NotBlank @Size(max = 500) String content,
            @Size(max = 10) List<@Pattern(regexp = "^[1-9][0-9]*$") String> mentionedUserIds,
            Boolean anonymous
    ) {}

    public record FavoriteReport(
            @Size(max = 20) List<@Pattern(regexp = "^[1-9][0-9]*$") String> groupIds
    ) {}

    public record FavoriteGroup(@NotBlank @Size(max = 30) String name) {}
}
