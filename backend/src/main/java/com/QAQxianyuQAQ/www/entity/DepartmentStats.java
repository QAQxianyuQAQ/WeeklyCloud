package com.QAQxianyuQAQ.www.entity;

public record DepartmentStats(
        int expectedMembers,
        int submittedMembers,
        double averageViews,
        int withInteraction,
        int withoutInteraction
) {}
