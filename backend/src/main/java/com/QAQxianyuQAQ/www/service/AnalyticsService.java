package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.entity.DepartmentStats;
import com.QAQxianyuQAQ.www.entity.PersonalStats;
import com.QAQxianyuQAQ.www.mapper.AnalyticsMapper;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.entity.Department;
import com.QAQxianyuQAQ.www.mapper.OrganizationMapper;
import com.QAQxianyuQAQ.www.dto.ReportRequests;
import com.QAQxianyuQAQ.www.entity.ReportRecord;
import com.QAQxianyuQAQ.www.entity.ReportTagRow;
import com.QAQxianyuQAQ.www.mapper.ReportMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {
    private final AnalyticsMapper mapper;
    private final OrganizationMapper organizationMapper;
    private final ReportMapper reportMapper;
    private final ReportService reports;

    public AnalyticsService(AnalyticsMapper mapper, OrganizationMapper organizationMapper,
                            ReportMapper reportMapper, ReportService reports) {
        this.mapper = mapper;
        this.organizationMapper = organizationMapper;
        this.reportMapper = reportMapper;
        this.reports = reports;
    }

    public Map<String, Object> department(CurrentUser user, long departmentId, int weekYear, int weekNo) {
        if (!user.isAdmin() && (!user.isLeader() || user.departmentId() != departmentId)) {
            throw ApiException.forbidden("无权查看该部门统计");
        }
        Department department = organizationMapper.findDepartment(departmentId);
        if (department == null) throw ApiException.notFound();
        DepartmentStats stats = mapper.departmentStats(departmentId, weekYear, weekNo);
        int expected = stats == null ? 0 : stats.expectedMembers();
        int submitted = stats == null ? 0 : stats.submittedMembers();
        List<ReportRecord> top = reportMapper.listReports(user.id(), user.departmentId(), user.role(),
                departmentId, weekYear, weekNo, null, ReportRequests.Scope.ALL_VISIBLE.name(),
                ReportRequests.Sort.HOT.name(), false, null, 3);
        Map<Long, List<String>> tags = top.isEmpty() ? Map.of() : reportMapper.listTags(
                top.stream().map(ReportRecord::getId).toList()).stream()
                .collect(Collectors.groupingBy(ReportTagRow::reportId,
                        Collectors.mapping(ReportTagRow::name, Collectors.toList())));
        List<Map<String, Object>> topViews = top.stream().map(report -> Map.<String, Object>of(
                "report", reports.summaryView(report, tags.getOrDefault(report.getId(), List.of()), user),
                "interactionScore", score(report))).toList();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("department", Map.of("id", department.getId().toString(), "code", department.getCode(),
                "name", department.getName()));
        data.put("weekYear", weekYear);
        data.put("weekNo", weekNo);
        data.put("expectedMembers", expected);
        data.put("submittedMembers", submitted);
        data.put("submissionRate", expected == 0 ? 0.0 : (double) submitted / expected);
        data.put("averageViews", stats == null ? 0.0 : stats.averageViews());
        data.put("interactionDistribution", Map.of(
                "withInteraction", stats == null ? 0 : stats.withInteraction(),
                "withoutInteraction", stats == null ? 0 : stats.withoutInteraction()));
        data.put("topReports", topViews);
        return data;
    }

    public Map<String, Object> personal(CurrentUser user, LocalDate from, LocalDate to) {
        if (from.isAfter(to) || ChronoUnit.DAYS.between(from, to) > 3660) {
            throw ApiException.badRequest("统计日期范围无效");
        }
        PersonalStats stats = mapper.personalStats(user.id(), from, to);
        return Map.of("from", from, "to", to, "reports", stats.reports(), "views", stats.views(),
                "likes", stats.likes(), "comments", stats.comments(), "favorites", stats.favorites());
    }

    private double score(ReportRecord report) {
        return report.getLikeCount() * 3 + report.getCommentCount() * 4
                + report.getFavoriteCount() * 5 + report.getViewUv() * 0.2;
    }
}
