package com.QAQxianyuQAQ.www.common.response;

import com.QAQxianyuQAQ.www.filter.RequestIdFilter;

public record ApiResponse<T>(String code, String message, T data, String requestId) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>("OK", "success", data, RequestIdFilter.currentRequestId());
    }

    public static <T> ApiResponse<T> created(T data) {
        return new ApiResponse<>("CREATED", "created", data, RequestIdFilter.currentRequestId());
    }

    public static <T> ApiResponse<T> accepted(T data) {
        return new ApiResponse<>("ACCEPTED", "accepted", data, RequestIdFilter.currentRequestId());
    }

    public static ApiResponse<Void> empty() {
        return ok(null);
    }
}
