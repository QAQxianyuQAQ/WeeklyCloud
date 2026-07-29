package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.util.CursorCodec;
import com.QAQxianyuQAQ.www.util.TextSanitizer;
import com.QAQxianyuQAQ.www.entity.MediaAsset;
import com.QAQxianyuQAQ.www.dto.ReportRequests;
import com.QAQxianyuQAQ.www.entity.ReportRecord;
import com.QAQxianyuQAQ.www.entity.ReportTagRow;
import com.QAQxianyuQAQ.www.entity.ReportWrite;
import com.QAQxianyuQAQ.www.mapper.ReportMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private final ReportMapper mapper;
    private final CursorCodec cursors;
    private final ObjectMapper objectMapper;

    public ReportService(ReportMapper mapper, CursorCodec cursors, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.cursors = cursors;
        this.objectMapper = objectMapper;
    }

    public PageData<Map<String, Object>> list(CurrentUser user, Long departmentId, Integer weekYear,
                                               Integer weekNo, String tag, ReportRequests.Scope scope,
                                               ReportRequests.Sort sort, boolean featuredOnly,
                                               String cursor, int limit) {
        List<ReportRecord> fetched = mapper.listReports(user.id(), user.departmentId(), user.role(),
                departmentId, weekYear, weekNo, tag == null ? null : tag.trim().toLowerCase(Locale.ROOT),
                scope.name(), sort.name(), featuredOnly, cursors.decode(cursor), limit + 1);
        boolean more = fetched.size() > limit;
        List<ReportRecord> page = more ? fetched.subList(0, limit) : fetched;
        Map<Long, List<String>> tags = tagsByReport(page);
        List<Map<String, Object>> views = page.stream()
                .map(report -> summaryView(report, tags.getOrDefault(report.getId(), List.of()), user))
                .toList();
        String next = more ? cursors.encode(page.get(page.size() - 1).getId()) : null;
        return new PageData<>(views, new PageData.CursorPage(next, more));
    }

    @Transactional
    public Map<String, Object> create(CurrentUser user, ReportRequests.Create request) {
        long departmentId = parseId(request.departmentId());
        requireDepartmentAllowed(user, departmentId);
        ReportWrite report = new ReportWrite();
        report.setAuthorId(user.id());
        report.setDepartmentId(departmentId);
        applyWeek(report, request.weekStart());
        report.setTitle(cleanTitle(request.title()));
        applySections(report, request.sections());
        report.setVisibility(request.visibility().name());
        if (mapper.activeReportForWeek(user.id(), report.getWeekYear(), report.getWeekNo(), null) > 0) {
            throw ApiException.conflict("REPORT_WEEK_CONFLICT", "该自然周已有周报");
        }
        List<String> tags = cleanTags(request.tags());
        List<Long> mediaIds = parseIds(request.mediaIds(), 5);
        validateMedia(user.id(), mediaIds);
        mapper.insertReport(report);
        replaceTags(report.getId(), tags);
        replaceMedia(report.getId(), mediaIds, user.id());
        return detail(user, report.getId());
    }

    public Map<String, Object> detail(CurrentUser user, long reportId) {
        ReportRecord report = requireVisible(user, reportId);
        List<String> tags = mapper.listTags(List.of(reportId)).stream().map(ReportTagRow::name).toList();
        Map<String, Object> view = new LinkedHashMap<>(summaryView(report, tags, user));
        view.put("sections", sectionsView(report));
        view.put("media", mapper.listMedia(reportId).stream().map(this::mediaView).toList());
        view.put("permissions", permissions(report, user));
        view.put("version", report.getVersion());
        view.put("editCount", report.getEditCount());
        return view;
    }

    @Transactional
    public Map<String, Object> update(CurrentUser user, long reportId, ReportRequests.Update request) {
        ReportRecord current = mapper.findOwned(reportId, user.id());
        if (current == null) throw ApiException.notFound();
        boolean any = request.weekStart() != null || request.title() != null || request.departmentId() != null
                || request.sections() != null || request.tags() != null || request.visibility() != null
                || request.mediaIds() != null;
        if (!any) throw ApiException.badRequest("至少提供一个需要修改的字段");
        if (current.getVersion() != request.version()) {
            throw ApiException.conflict("VERSION_CONFLICT", "周报已被其他页面修改，请刷新后重试");
        }

        List<String> currentTags = mapper.listTags(List.of(reportId)).stream().map(ReportTagRow::name).toList();
        mapper.insertRevision(current, user.id(), toJson(currentTags));
        ReportWrite updated = merge(current, request, user);
        if (mapper.activeReportForWeek(user.id(), updated.getWeekYear(), updated.getWeekNo(), reportId) > 0) {
            throw ApiException.conflict("REPORT_WEEK_CONFLICT", "该自然周已有周报");
        }
        if (mapper.updateReport(updated) == 0) {
            throw ApiException.conflict("VERSION_CONFLICT", "周报已被其他页面修改，请刷新后重试");
        }
        if (request.tags() != null) replaceTags(reportId, cleanTags(request.tags()));
        if (request.mediaIds() != null) replaceMedia(reportId, parseIds(request.mediaIds(), 5), user.id());
        return detail(user, reportId);
    }

    @Transactional
    public void delete(CurrentUser user, long reportId) {
        if (mapper.softDelete(reportId, user.id()) == 0 && !mapper.ownedReportExists(reportId, user.id())) {
            throw ApiException.notFound();
        }
    }

    @Transactional
    public Map<String, Object> recordView(CurrentUser user, long reportId, ReportRequests.ViewTrigger trigger) {
        ReportRecord report = requireVisible(user, reportId);
        if (report.getAuthorId() == user.id() || "PRIVATE".equals(report.getVisibility())) {
            return Map.of("counted", false, "currentViewUv", report.getViewUv());
        }
        Instant now = Instant.now();
        boolean counted = false;
        if (mapper.insertViewDedup(reportId, user.id(), now) == 1) {
            counted = true;
        } else {
            Instant previous = mapper.lockViewDedup(reportId, user.id());
            if (previous != null && !previous.isAfter(now.minusSeconds(86_400))) {
                mapper.updateViewDedup(reportId, user.id(), now);
                counted = true;
            }
        }
        if (counted) {
            mapper.insertViewEvent(UUID.randomUUID().toString(), reportId, user.id(), trigger.name(), now);
            mapper.incrementView(reportId);
        }
        return Map.of("counted", counted, "currentViewUv", mapper.viewCount(reportId));
    }

    public ReportRecord requireVisible(CurrentUser user, long reportId) {
        ReportRecord report = mapper.findVisible(reportId, user.id(), user.departmentId(), user.role());
        if (report == null) throw ApiException.notFound();
        return report;
    }

    public Map<String, Object> summaryView(ReportRecord report, List<String> tags, CurrentUser viewer) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", Long.toString(report.getId()));
        view.put("title", report.getTitle());
        view.put("author", authorView(report));
        view.put("department", departmentView(report.getDepartmentId(), report.getDepartmentCode(), report.getDepartmentName()));
        view.put("weekYear", report.getWeekYear());
        view.put("weekNo", report.getWeekNo());
        view.put("weekStart", report.getWeekStart());
        view.put("weekEnd", report.getWeekEnd());
        view.put("visibility", report.getVisibility());
        view.put("excerpt", excerpt(report));
        view.put("tags", tags);
        view.put("counts", Map.of("viewUv", report.getViewUv(), "likes", report.getLikeCount(),
                "comments", report.getCommentCount(), "favorites", report.getFavoriteCount()));
        Map<String, Object> viewerState = new LinkedHashMap<>();
        viewerState.put("liked", report.isLiked());
        viewerState.put("favorited", report.isFavorited());
        viewerState.put("favoriteGroupIds", report.isFavorited()
                ? mapper.listFavoriteGroupIds(report.getId(), viewer.id()).stream().map(Object::toString).toList()
                : List.of());
        viewerState.put("canInteract", !"PRIVATE".equals(report.getVisibility()));
        view.put("viewerState", viewerState);
        view.put("publishedAt", report.getPublishedAt());
        view.put("editedAt", report.getEditedAt());
        view.put("pinned", report.getPinnedAt() != null);
        view.put("featured", report.getFeaturedAt() != null);
        return view;
    }

    private ReportWrite merge(ReportRecord current, ReportRequests.Update request, CurrentUser user) {
        ReportWrite write = new ReportWrite();
        write.setId(current.getId());
        write.setAuthorId(user.id());
        long departmentId = request.departmentId() == null ? current.getDepartmentId() : parseId(request.departmentId());
        requireDepartmentAllowed(user, departmentId);
        write.setDepartmentId(departmentId);
        applyWeek(write, request.weekStart() == null ? current.getWeekStart() : request.weekStart());
        write.setTitle(request.title() == null ? current.getTitle() : cleanTitle(request.title()));
        if (request.sections() == null) {
            write.setBodyProgress(current.getBodyProgress());
            write.setBodyProblem(current.getBodyProblem());
            write.setNoBlock(current.isNoBlock());
            write.setBodyPlan(current.getBodyPlan());
            write.setBodyIdea(current.getBodyIdea());
        } else applySections(write, request.sections());
        write.setVisibility(request.visibility() == null ? current.getVisibility() : request.visibility().name());
        write.setVersion(request.version());
        return write;
    }

    private void applyWeek(ReportWrite report, LocalDate start) {
        if (start == null || start.getDayOfWeek() != DayOfWeek.MONDAY) {
            throw ApiException.badRequest("weekStart 必须是 ISO 自然周的周一");
        }
        int year = start.get(WeekFields.ISO.weekBasedYear());
        int week = start.get(WeekFields.ISO.weekOfWeekBasedYear());
        if (year < 2020 || year > 2100) throw ApiException.badRequest("周报年份超出范围");
        report.setWeekStart(start);
        report.setWeekEnd(start.plusDays(6));
        report.setWeekYear(year);
        report.setWeekNo(week);
    }

    private void applySections(ReportWrite report, ReportRequests.Sections sections) {
        String progress = TextSanitizer.markdown(sections.progress());
        String problem = TextSanitizer.markdown(sections.problem());
        String plan = TextSanitizer.markdown(sections.plan());
        String idea = TextSanitizer.markdown(sections.idea());
        if (progress.isBlank() || plan.isBlank()) throw ApiException.badRequest("本周进展和下周计划不能为空");
        if (problem.isBlank() && !sections.noBlock()) throw ApiException.badRequest("问题为空时必须勾选本周无阻塞");
        int length = TextSanitizer.codePointLength(progress) + TextSanitizer.codePointLength(problem)
                + TextSanitizer.codePointLength(plan) + TextSanitizer.codePointLength(idea);
        if (length < 50 || length > 5000) throw ApiException.badRequest("四段正文合计需为 50-5000 字");
        report.setBodyProgress(progress);
        report.setBodyProblem(problem);
        report.setNoBlock(sections.noBlock());
        report.setBodyPlan(plan);
        report.setBodyIdea(idea);
    }

    private List<String> cleanTags(List<String> values) {
        if (values == null) return List.of();
        Map<String, String> unique = new LinkedHashMap<>();
        for (String value : values) {
            String clean = TextSanitizer.plainText(value);
            if (clean.isBlank() || TextSanitizer.codePointLength(clean) > 20) throw ApiException.badRequest("标签长度需为 1-20 字");
            unique.putIfAbsent(clean.toLowerCase(Locale.ROOT), clean);
        }
        if (unique.size() != values.size()) throw ApiException.badRequest("标签不能重复");
        return List.copyOf(unique.values());
    }

    private void replaceTags(long reportId, List<String> tags) {
        mapper.deleteReportTags(reportId);
        for (String tag : tags) {
            String normalized = tag.toLowerCase(Locale.ROOT);
            mapper.insertTag(tag, normalized);
            mapper.attachTag(reportId, mapper.findTagId(normalized));
        }
    }

    private void validateMedia(long userId, List<Long> mediaIds) {
        if (!mediaIds.isEmpty() && mapper.countOwnedTemporaryMedia(mediaIds, userId) != mediaIds.size()) {
            throw ApiException.badRequest("图片不存在、已过期或不属于当前用户");
        }
    }

    private void replaceMedia(long reportId, List<Long> mediaIds, long userId) {
        mapper.deleteAttachments(reportId);
        validateMedia(userId, mediaIds);
        for (int index = 0; index < mediaIds.size(); index++) {
            mapper.attachMedia(reportId, mediaIds.get(index), index + 1);
        }
    }

    private List<Long> parseIds(List<String> ids, int max) {
        if (ids == null) return List.of();
        if (ids.size() > max) throw ApiException.badRequest("资源数量超出限制");
        LinkedHashSet<Long> parsed = ids.stream().map(this::parseId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (parsed.size() != ids.size()) throw ApiException.badRequest("资源编号不能重复");
        return List.copyOf(parsed);
    }

    private Map<Long, List<String>> tagsByReport(List<ReportRecord> reports) {
        if (reports.isEmpty()) return Map.of();
        return mapper.listTags(reports.stream().map(ReportRecord::getId).toList()).stream()
                .collect(Collectors.groupingBy(ReportTagRow::reportId, LinkedHashMap::new,
                        Collectors.mapping(ReportTagRow::name, Collectors.toList())));
    }

    private Map<String, Object> sectionsView(ReportRecord report) {
        return Map.of("progress", report.getBodyProgress(), "problem", report.getBodyProblem(),
                "noBlock", report.isNoBlock(), "plan", report.getBodyPlan(), "idea", report.getBodyIdea());
    }

    private Map<String, Object> permissions(ReportRecord report, CurrentUser user) {
        boolean owner = report.getAuthorId() == user.id();
        boolean departmentLeader = user.isLeader() && report.getDepartmentId() == user.departmentId();
        return Map.of("canEdit", owner, "canDelete", owner,
                "canPin", user.isAdmin() || departmentLeader,
                "canFeature", user.isAdmin(),
                "canDeleteComments", owner || user.isAdmin() || departmentLeader);
    }

    private Map<String, Object> authorView(ReportRecord report) {
        Map<String, Object> author = new LinkedHashMap<>();
        author.put("id", report.getAuthorId().toString());
        author.put("name", report.getAuthorName());
        author.put("avatarUrl", report.getAuthorAvatarMediaId() == null ? null
                : "/api/v1/media/" + report.getAuthorAvatarMediaId() + "/content");
        author.put("department", departmentView(report.getAuthorDepartmentId(),
                report.getAuthorDepartmentCode(), report.getAuthorDepartmentName()));
        author.put("role", report.getAuthorRole());
        return author;
    }

    private Map<String, Object> departmentView(long id, String code, String name) {
        return Map.of("id", Long.toString(id), "code", code, "name", name);
    }

    private Map<String, Object> mediaView(MediaAsset media) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", media.getId().toString());
        view.put("url", "/api/v1/media/" + media.getId() + "/content");
        view.put("mimeType", media.getMimeType());
        view.put("sizeBytes", media.getSizeBytes());
        view.put("width", media.getWidth());
        view.put("height", media.getHeight());
        view.put("altText", media.getAltText());
        return view;
    }

    private String excerpt(ReportRecord report) {
        String combined = String.join(" ", report.getBodyProgress(), report.getBodyProblem(),
                report.getBodyPlan(), report.getBodyIdea()).replaceAll("[#*_>`\\[\\]()~-]", "")
                .replaceAll("\\s+", " ").trim();
        int points = combined.codePointCount(0, combined.length());
        return points <= 240 ? combined : combined.substring(0, combined.offsetByCodePoints(0, 240));
    }

    private String cleanTitle(String value) {
        String title = TextSanitizer.plainText(value);
        if (title.isBlank() || TextSanitizer.codePointLength(title) > 40) throw ApiException.badRequest("标题长度需为 1-40 字");
        return title;
    }

    private void requireDepartmentAllowed(CurrentUser user, long departmentId) {
        if (!user.isAdmin() && departmentId != user.departmentId()) throw ApiException.forbidden("不能代其他部门发布周报");
    }

    private long parseId(String value) {
        try {
            long parsed = Long.parseLong(value);
            if (parsed <= 0) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException exception) {
            throw ApiException.badRequest("编号无效");
        }
    }

    private String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw new IllegalStateException(exception); }
    }
}
