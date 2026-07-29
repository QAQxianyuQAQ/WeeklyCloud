package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.common.response.PageData;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.util.CursorCodec;
import com.QAQxianyuQAQ.www.entity.NotificationRecord;
import com.QAQxianyuQAQ.www.mapper.NotificationMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    private final NotificationMapper mapper;
    private final CursorCodec cursors;
    private final ObjectMapper objectMapper;

    public NotificationService(NotificationMapper mapper, CursorCodec cursors, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.cursors = cursors;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> list(CurrentUser user, boolean unreadOnly, String cursor, int limit) {
        List<NotificationRecord> fetched = mapper.list(user.id(), unreadOnly, cursors.decode(cursor), limit + 1);
        boolean more = fetched.size() > limit;
        List<NotificationRecord> page = more ? fetched.subList(0, limit) : fetched;
        String next = more ? cursors.encode(page.get(page.size() - 1).getId()) : null;
        return Map.of("items", page.stream().map(this::view).toList(),
                "page", new PageData.CursorPage(next, more), "unreadCount", mapper.unreadCount(user.id()));
    }

    public long unreadCount(CurrentUser user) {
        return mapper.unreadCount(user.id());
    }

    @Transactional
    public void markRead(CurrentUser user, long notificationId) {
        if (mapper.markRead(notificationId, user.id()) == 0 && !mapper.exists(notificationId, user.id())) {
            throw ApiException.notFound();
        }
    }

    @Transactional
    public void markAllRead(CurrentUser user) {
        mapper.markAllRead(user.id());
    }

    private Map<String, Object> view(NotificationRecord record) {
        Map<String, Object> payload;
        try {
            payload = objectMapper.readValue(record.getPayload(), new TypeReference<>() {});
        } catch (Exception exception) {
            payload = new LinkedHashMap<>();
        }
        payload.put("actorCount", record.getActorCount());
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", record.getId().toString());
        view.put("type", record.getType());
        view.put("title", record.getTitle());
        view.put("read", record.isRead());
        view.put("readAt", record.getReadAt());
        view.put("createdAt", record.getCreatedAt());
        view.put("payload", payload);
        return view;
    }
}
