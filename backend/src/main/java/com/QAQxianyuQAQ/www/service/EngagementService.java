package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.util.CursorCodec;
import com.QAQxianyuQAQ.www.util.HashUtils;
import com.QAQxianyuQAQ.www.util.TextSanitizer;
import com.QAQxianyuQAQ.www.filter.RequestIdFilter;
import com.QAQxianyuQAQ.www.dto.EngagementRequests;
import com.QAQxianyuQAQ.www.entity.CommentRecord;
import com.QAQxianyuQAQ.www.entity.FavoriteGroupRecord;
import com.QAQxianyuQAQ.www.mapper.EngagementMapper;
import com.QAQxianyuQAQ.www.entity.UserAccount;
import com.QAQxianyuQAQ.www.entity.ReportRecord;
import com.QAQxianyuQAQ.www.entity.ReportTagRow;
import com.QAQxianyuQAQ.www.mapper.ReportMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EngagementService {
    private final EngagementMapper mapper;
    private final ReportMapper reportMapper;
    private final ReportService reports;
    private final OrganizationService organization;
    private final CursorCodec cursors;
    private final RateLimitService rateLimit;
    private final IdempotencyService idempotency;

    public EngagementService(EngagementMapper mapper, ReportMapper reportMapper, ReportService reports,
                             OrganizationService organization, CursorCodec cursors, RateLimitService rateLimit,
                             IdempotencyService idempotency) {
        this.mapper = mapper;
        this.reportMapper = reportMapper;
        this.reports = reports;
        this.organization = organization;
        this.cursors = cursors;
        this.rateLimit = rateLimit;
        this.idempotency = idempotency;
    }

    @Transactional
    public Map<String, Object> setLike(CurrentUser user, long reportId, boolean liked) {
        rateLimit.check("like:" + user.id(), 30, Duration.ofMinutes(1));
        ReportRecord report = requireInteractive(user, reportId);
        int changed = liked ? mapper.insertLike(reportId, user.id()) : mapper.deleteLike(reportId, user.id());
        if (liked && changed == 1 && report.getAuthorId() != user.id()) {
            mapper.notifyLike(report.getAuthorId(), reportId);
        }
        return Map.of("liked", liked, "likeCount", mapper.likeCount(reportId));
    }

    public PageData<Map<String, Object>> likers(CurrentUser user, long reportId, String cursor, int limit) {
        ReportRecord report = reports.requireVisible(user, reportId);
        if (!user.isAdmin() && report.getAuthorId() != user.id()
                && report.getDepartmentId() != user.departmentId()) throw ApiException.notFound();
        List<UserAccount> fetched = mapper.listLikers(reportId, cursors.decode(cursor), limit + 1);
        boolean more = fetched.size() > limit;
        List<UserAccount> page = more ? fetched.subList(0, limit) : fetched;
        String next = more ? cursors.encode(page.get(page.size() - 1).getId()) : null;
        return new PageData<>(page.stream().map(organization::summaryView).toList(),
                new PageData.CursorPage(next, more));
    }

    public Map<String, Object> comments(CurrentUser user, long reportId, String cursor, int limit) {
        ReportRecord report = reports.requireVisible(user, reportId);
        List<CommentRecord> fetched = mapper.listRootComments(reportId, cursors.decode(cursor), limit + 1);
        boolean more = fetched.size() > limit;
        List<CommentRecord> roots = more ? fetched.subList(0, limit) : fetched;
        Map<Long, List<CommentRecord>> replies = roots.isEmpty() ? Map.of()
                : mapper.listReplies(roots.stream().map(CommentRecord::getId).toList()).stream()
                .collect(Collectors.groupingBy(CommentRecord::getParentId, LinkedHashMap::new, Collectors.toList()));
        List<Map<String, Object>> items = roots.stream().map(root -> commentView(root,
                replies.getOrDefault(root.getId(), List.of()), user)).toList();
        String next = more ? cursors.encode(roots.get(roots.size() - 1).getId()) : null;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("page", new PageData.CursorPage(next, more));
        data.put("total", report.getCommentCount());
        data.put("anonymousCommentsEnabled", mapper.anonymousCommentsEnabled());
        return data;
    }

    @Transactional
    public Map<String, Object> createComment(CurrentUser user, long reportId, String idempotencyKey,
                                              EngagementRequests.CreateComment request) {
        String requestHash = idempotency.fingerprint(Map.of("reportId", reportId, "request", request));
        return idempotency.execute(user.id(), "comment:create:" + reportId, idempotencyKey, requestHash,
                () -> createCommentOnce(user, reportId, request));
    }

    private Map<String, Object> createCommentOnce(CurrentUser user, long reportId,
                                                   EngagementRequests.CreateComment request) {
        rateLimit.check("comment:" + user.id(), 10, Duration.ofMinutes(1));
        ReportRecord report = requireInteractive(user, reportId);
        String content = TextSanitizer.plainText(request.content());
        int length = TextSanitizer.codePointLength(content);
        if (length < 1 || length > 500) throw ApiException.badRequest("评论长度需为 1-500 字");
        String normalizedHash = HashUtils.sha256(content.toLowerCase(Locale.ROOT));
        if (mapper.recentDuplicateComment(user.id(), reportId, normalizedHash) > 0) {
            throw ApiException.conflict("DUPLICATE_COMMENT", "请勿重复提交相同评论");
        }
        Long parentId = request.parentId() == null ? null : parseId(request.parentId());
        if (parentId != null) {
            CommentRecord parent = mapper.findComment(parentId);
            if (parent == null || parent.getReportId() != reportId || parent.getParentId() != null) {
                throw ApiException.notFound();
            }
        }
        boolean anonymous = Boolean.TRUE.equals(request.anonymous());
        if (anonymous && !mapper.anonymousCommentsEnabled()) throw ApiException.badRequest("匿名评论功能未启用");
        List<Long> mentioned = parseIds(request.mentionedUserIds(), 10);
        if (!mentioned.isEmpty() && mapper.countMentionableUsers(mentioned, user.departmentId()) != mentioned.size()) {
            throw ApiException.badRequest("只能提及本部门有效成员");
        }
        CommentRecord comment = new CommentRecord();
        comment.setReportId(reportId);
        comment.setUserId(user.id());
        comment.setParentId(parentId);
        comment.setContent(content);
        comment.setOriginalHash(normalizedHash);
        comment.setAnonymous(anonymous);
        mapper.insertComment(comment);
        for (long mentionedId : mentioned) {
            mapper.insertMention(comment.getId(), mentionedId);
            if (mentionedId != user.id()) mapper.notifyMention(mentionedId, reportId, comment.getId());
        }
        if (report.getAuthorId() != user.id() && !mentioned.contains(report.getAuthorId())) {
            mapper.notifyComment(report.getAuthorId(), reportId, comment.getId());
        }
        CommentRecord saved = mapper.findComment(comment.getId());
        return commentView(saved, List.of(), user);
    }

    @Transactional
    public void deleteComment(CurrentUser user, long commentId) {
        CommentRecord comment = mapper.findComment(commentId);
        if (comment == null) throw ApiException.notFound();
        boolean allowed = comment.getUserId() == user.id() || comment.getReportAuthorId() == user.id()
                || user.isAdmin() || (user.isLeader() && comment.getReportDepartmentId() == user.departmentId());
        if (!allowed) throw ApiException.notFound();
        if (comment.getDeletedAt() != null) return;
        mapper.insertCommentAudit(comment, user.id(), RequestIdFilter.currentRequestId());
        mapper.softDeleteComment(commentId, user.id());
    }

    @Transactional
    public Map<String, Object> favorite(CurrentUser user, long reportId, List<String> groupValues) {
        requireInteractive(user, reportId);
        List<Long> groupIds = parseIds(groupValues, 20);
        validateGroups(user.id(), groupIds);
        mapper.insertFavorite(reportId, user.id());
        for (long groupId : groupIds) mapper.addToGroup(groupId, reportId, user.id());
        return favoriteState(user.id(), reportId, true);
    }

    @Transactional
    public Map<String, Object> unfavorite(CurrentUser user, long reportId) {
        reports.requireVisible(user, reportId);
        mapper.deleteFavorite(reportId, user.id());
        return favoriteState(user.id(), reportId, false);
    }

    public PageData<Map<String, Object>> favorites(CurrentUser user, Long groupId, String q,
                                                    String cursor, int limit) {
        if (groupId != null && mapper.findGroup(groupId, user.id()) == null) throw ApiException.notFound();
        String query = q == null ? null : TextSanitizer.plainText(q);
        List<ReportRecord> fetched = reportMapper.listFavoriteReports(user.id(), user.departmentId(), user.role(),
                groupId, query, cursors.decode(cursor), limit + 1);
        boolean more = fetched.size() > limit;
        List<ReportRecord> page = more ? fetched.subList(0, limit) : fetched;
        Map<Long, List<String>> tags = page.isEmpty() ? Map.of() : reportMapper.listTags(
                page.stream().map(ReportRecord::getId).toList()).stream()
                .collect(Collectors.groupingBy(ReportTagRow::reportId,
                        Collectors.mapping(ReportTagRow::name, Collectors.toList())));
        List<Map<String, Object>> items = page.stream().map(report -> {
            Map<String, Object> view = new LinkedHashMap<>(reports.summaryView(report,
                    tags.getOrDefault(report.getId(), List.of()), user));
            view.put("favoritedAt", report.getFavoritedAt());
            view.put("groupIds", mapper.favoriteGroupIds(report.getId(), user.id()).stream().map(Object::toString).toList());
            return view;
        }).toList();
        String next = more ? cursors.encode(page.get(page.size() - 1).getId()) : null;
        return new PageData<>(items, new PageData.CursorPage(next, more));
    }

    public List<Map<String, Object>> groups(CurrentUser user) {
        return mapper.listGroups(user.id()).stream().map(this::groupView).toList();
    }

    @Transactional
    public Map<String, Object> createGroup(CurrentUser user, String rawName) {
        FavoriteGroupRecord group = new FavoriteGroupRecord();
        group.setUserId(user.id());
        group.setName(cleanGroupName(rawName));
        mapper.insertGroup(group);
        return groupView(mapper.findGroup(group.getId(), user.id()));
    }

    @Transactional
    public Map<String, Object> updateGroup(CurrentUser user, long groupId, String rawName) {
        if (mapper.updateGroup(groupId, user.id(), cleanGroupName(rawName)) == 0) throw ApiException.notFound();
        return groupView(mapper.findGroup(groupId, user.id()));
    }

    @Transactional
    public void deleteGroup(CurrentUser user, long groupId) {
        if (mapper.deleteGroup(groupId, user.id()) == 0) throw ApiException.notFound();
    }

    @Transactional
    public Map<String, Object> setGroupMembership(CurrentUser user, long groupId, long reportId, boolean included) {
        if (mapper.findGroup(groupId, user.id()) == null || !mapper.favoriteExists(reportId, user.id())) {
            throw ApiException.notFound();
        }
        reports.requireVisible(user, reportId);
        if (included) mapper.addToGroup(groupId, reportId, user.id());
        else mapper.removeFromGroup(groupId, reportId, user.id());
        return favoriteState(user.id(), reportId, true);
    }

    private ReportRecord requireInteractive(CurrentUser user, long reportId) {
        ReportRecord report = reports.requireVisible(user, reportId);
        if ("PRIVATE".equals(report.getVisibility())) throw ApiException.notFound();
        return report;
    }

    private Map<String, Object> favoriteState(long userId, long reportId, boolean favorited) {
        return Map.of("favorited", favorited, "favoriteCount", mapper.favoriteCount(reportId),
                "groupIds", favorited
                        ? mapper.favoriteGroupIds(reportId, userId).stream().map(Object::toString).toList()
                        : List.of());
    }

    private Map<String, Object> commentView(CommentRecord comment, List<CommentRecord> replies, CurrentUser viewer) {
        Map<String, Object> view = commentBase(comment, viewer);
        view.put("replies", replies.stream().map(reply -> commentBase(reply, viewer)).toList());
        return view;
    }

    private Map<String, Object> commentBase(CommentRecord comment, CurrentUser viewer) {
        boolean deleted = comment.getDeletedAt() != null;
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", comment.getId().toString());
        view.put("reportId", comment.getReportId().toString());
        view.put("parentId", comment.getParentId() == null ? null : comment.getParentId().toString());
        view.put("author", deleted || comment.isAnonymous() ? null : commentAuthor(comment));
        view.put("content", deleted ? "评论已删除" : comment.getContent());
        view.put("anonymous", comment.isAnonymous());
        view.put("authorReply", comment.getUserId().equals(comment.getReportAuthorId()));
        view.put("deleted", deleted);
        view.put("canDelete", canDeleteComment(comment, viewer));
        view.put("createdAt", comment.getCreatedAt());
        return view;
    }

    private Map<String, Object> commentAuthor(CommentRecord comment) {
        Map<String, Object> author = new LinkedHashMap<>();
        author.put("id", comment.getUserId().toString());
        author.put("name", comment.getAuthorName());
        author.put("avatarUrl", comment.getAuthorAvatarMediaId() == null ? null
                : "/api/v1/media/" + comment.getAuthorAvatarMediaId() + "/content");
        author.put("department", Map.of("id", comment.getAuthorDepartmentId().toString(),
                "code", comment.getAuthorDepartmentCode(), "name", comment.getAuthorDepartmentName()));
        author.put("role", comment.getAuthorRole());
        return author;
    }

    private boolean canDeleteComment(CommentRecord comment, CurrentUser viewer) {
        return comment.getUserId() == viewer.id() || comment.getReportAuthorId() == viewer.id()
                || viewer.isAdmin() || (viewer.isLeader() && comment.getReportDepartmentId() == viewer.departmentId());
    }

    private Map<String, Object> groupView(FavoriteGroupRecord group) {
        return Map.of("id", group.getId().toString(), "name", group.getName(), "itemCount", group.getItemCount(),
                "createdAt", group.getCreatedAt(), "updatedAt", group.getUpdatedAt());
    }

    private void validateGroups(long userId, List<Long> groupIds) {
        if (!groupIds.isEmpty() && mapper.countOwnedGroups(groupIds, userId) != groupIds.size()) {
            throw ApiException.badRequest("收藏分组不存在或不属于当前用户");
        }
    }

    private List<Long> parseIds(List<String> values, int max) {
        if (values == null) return List.of();
        if (values.size() > max) throw ApiException.badRequest("资源数量超出限制");
        LinkedHashSet<Long> ids = values.stream().map(this::parseId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (ids.size() != values.size()) throw ApiException.badRequest("资源编号不能重复");
        return List.copyOf(ids);
    }

    private long parseId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException exception) {
            throw ApiException.badRequest("编号无效");
        }
    }

    private String cleanGroupName(String raw) {
        String value = TextSanitizer.plainText(raw);
        if (value.isBlank() || TextSanitizer.codePointLength(value) > 30) {
            throw ApiException.badRequest("分组名称长度需为 1-30 字");
        }
        return value;
    }
}
