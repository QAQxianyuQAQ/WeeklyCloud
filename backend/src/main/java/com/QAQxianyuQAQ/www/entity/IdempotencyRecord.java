package com.QAQxianyuQAQ.www.entity;

public record IdempotencyRecord(String requestHash, int responseStatus, String responseBody) {}
