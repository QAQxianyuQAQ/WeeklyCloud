package com.QAQxianyuQAQ.www.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.QAQxianyuQAQ.www.entity.IdempotencyRecord;
import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.mapper.IdempotencyMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class IdempotencyServiceTest {
    @Test
    void repeatedKeyReturnsStoredResponseWithoutRunningActionTwice() {
        MemoryMapper mapper = new MemoryMapper();
        IdempotencyService service = new IdempotencyService(mapper, new ObjectMapper());
        AtomicInteger calls = new AtomicInteger();

        Map<String, Object> first = service.execute(7L, "comment:create:1", "key", "same-hash",
                () -> Map.of("id", Integer.toString(calls.incrementAndGet())));
        Map<String, Object> replay = service.execute(7L, "comment:create:1", "key", "same-hash",
                () -> Map.of("id", Integer.toString(calls.incrementAndGet())));

        assertThat(first).isEqualTo(Map.of("id", "1"));
        assertThat(replay).isEqualTo(first);
        assertThat(calls).hasValue(1);
    }

    @Test
    void repeatedKeyWithDifferentPayloadIsRejected() {
        MemoryMapper mapper = new MemoryMapper();
        IdempotencyService service = new IdempotencyService(mapper, new ObjectMapper());
        service.execute(7L, "media:image-upload", "key", "first", () -> Map.of("id", "1"));

        assertThatThrownBy(() -> service.execute(7L, "media:image-upload", "key", "different",
                () -> Map.of("id", "2")))
                .isInstanceOf(ApiException.class)
                .extracting(exception -> ((ApiException) exception).code())
                .isEqualTo("IDEMPOTENCY_KEY_REUSED");
    }

    private static final class MemoryMapper implements IdempotencyMapper {
        private IdempotencyRecord record;

        @Override public int deleteExpired(long userId, String operation, String key) { return 0; }

        @Override
        public int reserve(long userId, String operation, String key, String requestHash) {
            if (record != null) return 0;
            record = new IdempotencyRecord(requestHash, 202, "{}");
            return 1;
        }

        @Override public IdempotencyRecord lock(long userId, String operation, String key) { return record; }

        @Override
        public int complete(long userId, String operation, String key, int status, String body) {
            record = new IdempotencyRecord(record.requestHash(), status, body);
            return 1;
        }
    }
}
