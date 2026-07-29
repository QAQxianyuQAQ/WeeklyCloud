package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.DepartmentStats;
import com.QAQxianyuQAQ.www.entity.PersonalStats;
import java.time.LocalDate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AnalyticsMapper {
    @Select("""
            SELECT
              (SELECT COUNT(*) FROM users u WHERE u.department_id=#{departmentId} AND u.status='ACTIVE') expected_members,
              COUNT(DISTINCT CASE WHEN r.visibility<>'PRIVATE' THEN r.author_id END) submitted_members,
              COALESCE(AVG(CASE WHEN r.visibility<>'PRIVATE' THEN r.view_uv END),0) average_views,
              COALESCE(SUM(CASE WHEN r.visibility<>'PRIVATE' AND (r.like_count+r.comment_count+r.favorite_count)>0 THEN 1 ELSE 0 END),0) with_interaction,
              COALESCE(SUM(CASE WHEN r.visibility<>'PRIVATE' AND (r.like_count+r.comment_count+r.favorite_count)=0 THEN 1 ELSE 0 END),0) without_interaction
            FROM reports r WHERE r.department_id=#{departmentId} AND r.week_year=#{weekYear}
              AND r.week_no=#{weekNo} AND r.status='PUBLISHED'
            """)
    DepartmentStats departmentStats(@Param("departmentId") long departmentId,
                                    @Param("weekYear") int weekYear, @Param("weekNo") int weekNo);

    @Select("""
            SELECT COUNT(*) reports,COALESCE(SUM(view_uv),0) views,COALESCE(SUM(like_count),0) likes,
              COALESCE(SUM(comment_count),0) comments,COALESCE(SUM(favorite_count),0) favorites
            FROM reports WHERE author_id=#{userId} AND status='PUBLISHED'
              AND week_start BETWEEN #{from} AND #{to}
            """)
    PersonalStats personalStats(@Param("userId") long userId, @Param("from") LocalDate from,
                                @Param("to") LocalDate to);
}
