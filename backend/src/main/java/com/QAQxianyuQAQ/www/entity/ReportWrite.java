package com.QAQxianyuQAQ.www.entity;

import java.time.LocalDate;

public class ReportWrite {
    private Long id;
    private long authorId;
    private long departmentId;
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
    private int version;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public long getAuthorId() { return authorId; }
    public void setAuthorId(long authorId) { this.authorId = authorId; }
    public long getDepartmentId() { return departmentId; }
    public void setDepartmentId(long departmentId) { this.departmentId = departmentId; }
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
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
}
