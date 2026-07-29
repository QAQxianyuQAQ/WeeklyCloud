package com.QAQxianyuQAQ.www.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextSanitizerTest {
    @Test
    void markdownRemovesHtmlAndDangerousProtocols() {
        String sanitized = TextSanitizer.markdown("  <script>alert(1)</script> [链接](javascript:run())  ");

        assertThat(sanitized).doesNotContain("<script>", "javascript:")
                .contains("alert(1)", "[链接]");
    }

    @Test
    void codePointLengthCountsChineseAndEmojiAsCodePoints() {
        assertThat(TextSanitizer.codePointLength("南邮A😀")).isEqualTo(4);
    }
}
