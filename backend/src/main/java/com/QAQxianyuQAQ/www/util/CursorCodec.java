package com.QAQxianyuQAQ.www.util;

import com.QAQxianyuQAQ.www.exception.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.springframework.stereotype.Component;

@Component
public class CursorCodec {
    public String encode(long id) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(Long.toString(id).getBytes(StandardCharsets.US_ASCII));
    }

    public Long decode(String cursor) {
        if (cursor == null || cursor.isBlank()) return null;
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.US_ASCII);
            long id = Long.parseLong(decoded);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (IllegalArgumentException exception) {
            throw ApiException.badRequest("分页游标无效");
        }
    }
}
