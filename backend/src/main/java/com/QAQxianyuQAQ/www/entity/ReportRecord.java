package com.QAQxianyuQAQ.www.entity;

import java.time.Instant;
import java.time.LocalDate;

public class ReportRecord {
    private Long id;
    private Long authorId;
    private String authorName;
    private Long authorAvatarMediaId;
    private String authorRole;
    private Long authorDepartmentId;
    private String authorDepartmentCode;
    private String authorDepartmentName;
    private Long departmentId;
    private String departmentCode;
    private String departmentName;
    private int weekYear;
    private int weekNo;
    private LocalDate weekStart;
    private LocalDate weekEnd;
    private String title;
    private String bodyProgress;
    private String bodyProblem;
    private boolean noBlock;
    private String bodyPlan;
    private String bodyIdea;
    private String visibility;
    private long viewUv;
    private long likeCount;
    private long commentCount;
    private long favoriteCount;
    private Instant pinnedAt;
    private Instant featuredAt;
    private Instant publishedAt;
    private Instant editedAt;
    private int editCount;
    private int version;
    private boolean liked;
    private boolean favorited;
    private Instant favoritedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAuthorId() { return authorId; }
    public void setAuthorId(Long authorId) { this.authorId = authorId; }
    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }
    public Long getAuthorAvatarMediaId() { return authorAvatarMediaId; }
    public void setAuthorAvatarMediaId(Long authorAvatarMediaId) { this.authorAvatarMediaId = authorAvatarMediaId; }
    public String getAuthorRole() { return authorRole; }
    public void setAuthorRole(String authorRole) { this.authorRole = authorRole; }
    public Long getAuthorDepartmentId() { return authorDepartmentId; }
    public void setAuthorDepartmentId(Long authorDepartmentId) { this.authorDepartmentId = authorDepartmentId; }
    public String getAuthorDepartmentCode() { return authorDepartmentCode; }
    public void setAuthorDepartmentCode(String authorDepartmentCode) { this.authorDepartmentCode = authorDepartmentCode; }
    public String getAuthorDepartmentName() { return authorDepartmentName; }
    public void setAuthorDepartmentName(String authorDepartmentName) { this.authorDepartmentName = authorDepartmentName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentCode() { return departmentCode; }
    public void setDepartmentCode(String departmentCode) { this.departmentCode = departmentCode; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public int getWeekYear() { return weekYear; }
    public void setWeekYear(int weekYear) { this.weekYear = weekYear; }
    public int getWeekNo() { return weekNo; }
    public void setWeekNo(int weekNo) { this.weekNo = weekNo; }
    public LocalDate getWeekStart() { return weekStart; }
    public void setWeekStart(LocalDate weekStart) { this.weekStart = weekStart; }
    public LocalDate getWeekEnd() { return weekEnd; }
    public void setWeekEnd(LocalDate weekEnd) { this.weekEnd = weekEnd; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBodyProgress() { return bodyProgress; }
    public void setBodyProgress(String bodyProgress) { this.bodyProgress = bodyProgress; }
    public String getBodyProblem() { return bodyProblem; }
    public void setBodyProblem(String bodyProblem) { this.bodyProblem = bodyProblem; }
    public boolean isNoBlock() { return noBlock; }
    public void setNoBlock(boolean noBlock) { this.noBlock = noBlock; }
    public String getBodyPlan() { return bodyPlan; }
    public void setBodyPlan(String bodyPlan) { this.bodyPlan = bodyPlan; }
    public String getBodyIdea() { return bodyIdea; }
    public void setBodyIdea(String bodyIdea) { this.bodyIdea = bodyIdea; }
    public String getVisibility() { return visibility; }
    public void setVisibility(String visibility) { this.visibility = visibility; }
    public long getViewUv() { return viewUv; }
    public void setViewUv(long viewUv) { this.viewUv = viewUv; }
    public long getLikeCount() { return likeCount; }
    public void setLikeCount(long likeCount) { this.likeCount = likeCount; }
    public long getCommentCount() { return commentCount; }
    public void setCommentCount(long commentCount) { this.commentCount = commentCount; }
    public long getFavoriteCount() { return favoriteCount; }
    public void setFavoriteCount(long favoriteCount) { this.favoriteCount = favoriteCount; }
    public Instant getPinnedAt() { return pinnedAt; }
    public void setPinnedAt(Instant pinnedAt) { this.pinnedAt = pinnedAt; }
    public Instant getFeaturedAt() { return featuredAt; }
    public void setFeaturedAt(Instant featuredAt) { this.featuredAt = featuredAt; }
    public Instant getPublishedAt() { return publishedAt; }
    public void setPublishedAt(Instant publishedAt) { this.publishedAt = publishedAt; }
    public Instant getEditedAt() { return editedAt; }
    public void setEditedAt(Instant editedAt) { this.editedAt = editedAt; }
    public int getEditCount() { return editCount; }
    public void setEditCount(int editCount) { this.editCount = editCount; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public boolean isLiked() { return liked; }
    public void setLiked(boolean liked) { this.liked = liked; }
    public boolean isFavorited() { return favorited; }
    public void setFavorited(boolean favorited) { this.favorited = favorited; }
    public Instant getFavoritedAt() { return favoritedAt; }
    public void setFavoritedAt(Instant favoritedAt) { this.favoritedAt = favoritedAt; }
}
