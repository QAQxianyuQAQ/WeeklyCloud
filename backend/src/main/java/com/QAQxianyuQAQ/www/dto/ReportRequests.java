package com.QAQxianyuQAQ.www.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public final class ReportRequests {
    private ReportRequests() {}

    public record Sections(
            @NotNull @Size(max = 5000) String progress,
            @NotNull @Size(max = 5000) String problem,
            @NotNull Boolean noBlock,
            @NotNull @Size(max = 5000) String plan,
            @NotNull @Size(max = 5000) String idea
    ) {}

    public record Create(
            @NotNull LocalDate weekStart,
            @NotBlank @Size(max = 40) String title,
            @NotBlank @Pattern(regexp = "^[1-9][0-9]*$") String departmentId,
            @NotNull @Valid Sections sections,
            @Size(max = 8) List<@NotBlank @Size(max = 20) String> tags,
            @NotNull Visibility visibility,
            @Size(max = 5) List<@Pattern(regexp = "^[1-9][0-9]*$") String> mediaIds
    ) {}

    public record Update(
            @NotNull @Min(0) Integer version,
            LocalDate weekStart,
            @Size(min = 1, max = 40) String title,
            @Pattern(regexp = "^[1-9][0-9]*$") String departmentId,
            @Valid Sections sections,
            @Size(max = 8) List<@NotBlank @Size(max = 20) String> tags,
            Visibility visibility,
            @Size(max = 5) List<@Pattern(regexp = "^[1-9][0-9]*$") String> mediaIds
    ) {}

    public enum Visibility { ALL, DEPARTMENT, PRIVATE }
    public enum Scope { ALL_VISIBLE, MY_REPORTS, MY_FAVORITES }
    public enum Sort { LATEST, HOT }
    public enum ViewTrigger { DWELL_3S, SCROLL_HALF }

    public record ViewEvent(@NotNull ViewTrigger trigger) {}
}
