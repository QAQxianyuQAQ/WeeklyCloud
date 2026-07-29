package com.QAQxianyuQAQ.www.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.QAQxianyuQAQ.www.exception.ApiException;
import com.QAQxianyuQAQ.www.util.CursorCodec;
import com.QAQxianyuQAQ.www.dto.ReportRequests;
import com.QAQxianyuQAQ.www.mapper.ReportMapper;
import com.QAQxianyuQAQ.www.security.CurrentUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReportServiceTest {
    private ReportMapper mapper;
    private ReportService service;
    private CurrentUser user;
    private AtomicInteger mapperCalls;

    @BeforeEach
    void setUp() {
        mapperCalls = new AtomicInteger();
        mapper = (ReportMapper) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {ReportMapper.class}, (proxy, method, arguments) -> {
                    mapperCalls.incrementAndGet();
                    Class<?> returnType = method.getReturnType();
                    if (returnType == boolean.class) return false;
                    if (returnType == int.class) return 0;
                    if (returnType == long.class) return 0L;
                    return null;
                });
        service = new ReportService(mapper, new CursorCodec(), new ObjectMapper());
        user = new CurrentUser(7L, 2L, "MEMBER", 0, Instant.now().plusSeconds(900));
    }

    @Test
    void createRejectsWeekStartThatIsNotMondayBeforeWriting() {
        ReportRequests.Create request = request(LocalDate.of(2026, 7, 28), validSections());

        assertThatThrownBy(() -> service.create(user, request))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("周一");
        org.assertj.core.api.Assertions.assertThat(mapperCalls).hasValue(0);
    }

    @Test
    void createRejectsSectionsShorterThanFiftyCodePointsBeforeWriting() {
        ReportRequests.Sections shortSections = new ReportRequests.Sections(
                "完成登录", "", true, "继续开发", "");

        assertThatThrownBy(() -> service.create(user,
                request(LocalDate.of(2026, 7, 27), shortSections)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("50-5000");
        org.assertj.core.api.Assertions.assertThat(mapperCalls).hasValue(0);
    }

    private ReportRequests.Create request(LocalDate weekStart, ReportRequests.Sections sections) {
        return new ReportRequests.Create(weekStart, "第 31 周周报", "2", sections,
                List.of("后端"), ReportRequests.Visibility.DEPARTMENT, List.of());
    }

    private ReportRequests.Sections validSections() {
        return new ReportRequests.Sections(
                "完成认证、周报、评论、收藏和浏览量统计接口的联调与异常路径检查。",
                "测试数据库的启动脚本仍需在持续集成环境中验证。", false,
                "补齐接口测试并完成部署文档和生产环境配置审查。", "继续简化重复查询。");
    }
}
