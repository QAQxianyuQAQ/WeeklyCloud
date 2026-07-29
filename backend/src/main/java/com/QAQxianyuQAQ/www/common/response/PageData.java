package com.QAQxianyuQAQ.www.common.response;

import java.util.List;

public record PageData<T>(List<T> items, CursorPage page) {
    public record CursorPage(String nextCursor, boolean hasMore) {}

    public static <T> PageData<T> of(List<T> fetched, int limit, String nextCursor) {
        boolean hasMore = fetched.size() > limit;
        List<T> items = hasMore ? fetched.subList(0, limit) : fetched;
        return new PageData<>(items, new CursorPage(hasMore ? nextCursor : null, hasMore));
    }
}
