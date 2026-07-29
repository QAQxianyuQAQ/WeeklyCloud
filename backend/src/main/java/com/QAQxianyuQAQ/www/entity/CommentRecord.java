package com.QAQxianyuQAQ.www.entity;

import java.time.Instant;

public class CommentRecord {
    private Long id;
    private Long reportId;
    private Long parentId;
    private Long userId;
    private String authorName;
    private Long authorAvatarMediaId;
    private String authorRole;
    private Long authorDepartmentId;
    private String authorDepartmentCode;
    private String authorDepartmentName;
    private String content;
    private String originalHash;
    private boolean anonymous;
    private Instant deletedAt;
    private Instant createdAt;
    private Long reportAuthorId;
    private Long reportDepartmentId;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getReportId() { return reportId; }
    public void setReportId(Long reportId) { this.reportId = reportId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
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
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getOriginalHash() { return originalHash; }
    public void setOriginalHash(String originalHash) { this.originalHash = originalHash; }
    public boolean isAnonymous() { return anonymous; }
    public void setAnonymous(boolean anonymous) { this.anonymous = anonymous; }
    public Instant getDeletedAt() { return deletedAt; }
    public void setDeletedAt(Instant deletedAt) { this.deletedAt = deletedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Long getReportAuthorId() { return reportAuthorId; }
    public void setReportAuthorId(Long reportAuthorId) { this.reportAuthorId = reportAuthorId; }
    public Long getReportDepartmentId() { return reportDepartmentId; }
    public void setReportDepartmentId(Long reportDepartmentId) { this.reportDepartmentId = reportDepartmentId; }
}
