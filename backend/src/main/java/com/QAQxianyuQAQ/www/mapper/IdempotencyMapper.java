package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.IdempotencyRecord;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface IdempotencyMapper {
    @Delete("""
            DELETE FROM idempotency_records
             WHERE user_id=#{userId} AND operation=#{operation} AND idempotency_key=#{key}
               AND expires_at<=UTC_TIMESTAMP(6)
            """)
    int deleteExpired(@Param("userId") long userId, @Param("operation") String operation,
                      @Param("key") String key);

    @Insert("""
            INSERT IGNORE INTO idempotency_records
              (idempotency_key,user_id,operation,request_hash,response_status,response_body,expires_at)
            VALUES(#{key},#{userId},#{operation},#{requestHash},202,JSON_OBJECT(),
                   DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 24 HOUR))
            """)
    int reserve(@Param("userId") long userId, @Param("operation") String operation,
                @Param("key") String key, @Param("requestHash") String requestHash);

    @Select("""
            SELECT request_hash,response_status,CAST(response_body AS CHAR) response_body
              FROM idempotency_records
             WHERE user_id=#{userId} AND operation=#{operation} AND idempotency_key=#{key}
             FOR UPDATE
            """)
    IdempotencyRecord lock(@Param("userId") long userId, @Param("operation") String operation,
                           @Param("key") String key);

    @Update("""
            UPDATE idempotency_records
               SET response_status=#{status},response_body=CAST(#{body} AS JSON)
             WHERE user_id=#{userId} AND operation=#{operation} AND idempotency_key=#{key}
            """)
    int complete(@Param("userId") long userId, @Param("operation") String operation,
                 @Param("key") String key, @Param("status") int status, @Param("body") String body);
}
