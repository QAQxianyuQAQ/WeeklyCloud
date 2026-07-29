package com.QAQxianyuQAQ.www.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.QAQxianyuQAQ.www.mapper.AnalyticsMapper;
import com.QAQxianyuQAQ.www.mapper.IdentityMapper;
import com.QAQxianyuQAQ.www.mapper.MediaMapper;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

class MyBatisMapperXmlTest {
    @Test
    void allMapperXmlFilesParseAndRegisterStatements() throws Exception {
        Configuration configuration = new Configuration();
        List<String> resources = List.of(
                "mapper/ReportMapper.xml",
                "mapper/EngagementMapper.xml",
                "mapper/GovernanceMapper.xml");

        for (String resource : resources) {
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resource)) {
                assertThat(input).as(resource).isNotNull();
                new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
            }
        }

        assertThat(configuration.getMappedStatementNames())
                .contains("com.QAQxianyuQAQ.www.mapper.ReportMapper.listReports",
                        "com.QAQxianyuQAQ.www.mapper.EngagementMapper.insertLike",
                        "com.QAQxianyuQAQ.www.mapper.GovernanceMapper.listUsers");
    }

    @Test
    void annotatedMapperSqlUsesExecutableOperatorsAndNestedParameterPaths() {
        Configuration configuration = new Configuration();
        configuration.addMapper(AnalyticsMapper.class);
        configuration.addMapper(MediaMapper.class);
        configuration.addMapper(IdentityMapper.class);

        String analyticsSql = configuration.getMappedStatement(AnalyticsMapper.class.getName()
                + ".departmentStats").getBoundSql(Map.of(
                        "departmentId", 1L, "weekYear", 2026, "weekNo", 31)).getSql();
        String mediaSql = configuration.getMappedStatement(MediaMapper.class.getName()
                + ".canAccess").getBoundSql(Map.of(
                        "mediaId", 1L, "userId", 2L, "departmentId", 1L, "role", "MEMBER")).getSql();
        List<String> refreshProperties = configuration.getMappedStatement(IdentityMapper.class.getName()
                + ".insertRefreshToken").getBoundSql(Map.of("token", new Object(), "userAgentHash", "hash"))
                .getParameterMappings().stream().map(mapping -> mapping.getProperty()).toList();

        assertThat(analyticsSql).contains("visibility<>'PRIVATE'", ")>0").doesNotContain("&lt;");
        assertThat(mediaSql).contains("status<>'DELETED'").doesNotContain("&lt;");
        assertThat(refreshProperties).contains("token.userId", "token.familyId", "token.expiresAt");
    }
}
