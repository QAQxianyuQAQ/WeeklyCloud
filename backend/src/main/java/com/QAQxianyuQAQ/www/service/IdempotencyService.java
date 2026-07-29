package com.QAQxianyuQAQ.www.service;

import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.entity.IdempotencyRecord;
import com.QAQxianyuQAQ.www.mapper.IdempotencyMapper;
import com.QAQxianyuQAQ.www.util.HashUtils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IdempotencyService {
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private final IdempotencyMapper mapper;
    private final ObjectMapper objectMapper;

    public IdempotencyService(IdempotencyMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    public String fingerprint(Object request) {
        try {
            return HashUtils.sha256(objectMapper.writeValueAsString(request));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cannot fingerprint idempotent request", exception);
        }
    }

    @Transactional
    public Map<String, Object> execute(long userId, String operation, String key, String requestHash,
                                       Supplier<Map<String, Object>> action) {
        if (key == null || key.isBlank()) return action.get();
        mapper.deleteExpired(userId, operation, key);
        if (mapper.reserve(userId, operation, key, requestHash) == 0) {
            IdempotencyRecord existing = mapper.lock(userId, operation, key);
            if (existing == null) throw ApiException.conflict("IDEMPOTENCY_CONFLICT", "幂等请求状态已变化，请重试");
            if (!HashUtils.constantTimeEquals(existing.requestHash(), requestHash)) {
                throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED", "该幂等键已用于不同请求");
            }
            if (existing.responseStatus() == 202) {
                throw ApiException.conflict("IDEMPOTENCY_IN_PROGRESS", "相同请求正在处理中，请稍后重试");
            }
            return fromJson(existing.responseBody());
        }

        Map<String, Object> response = action.get();
        mapper.complete(userId, operation, key, 201, toJson(response));
        return response;
    }

    private String toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Cannot store idempotent response", exception);
        }
    }

    private Map<String, Object> fromJson(String value) {
        try {
            return objectMapper.readValue(value, MAP_TYPE);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored idempotent response is invalid", exception);
        }
    }
}
