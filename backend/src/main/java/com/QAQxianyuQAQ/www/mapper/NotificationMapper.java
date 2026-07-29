package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.NotificationRecord;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface NotificationMapper {
    @Select("""
            <script>
            SELECT id,type,title,CAST(payload AS CHAR) AS payload,actor_count,is_read AS `read`,read_at,created_at
              FROM notifications WHERE user_id=#{userId}
             <if test='unreadOnly'>AND is_read=FALSE</if>
             <if test='cursor != null'>AND id &lt; #{cursor}</if>
             ORDER BY created_at DESC,id DESC LIMIT #{limit}
            </script>
            """)
    List<NotificationRecord> list(@Param("userId") long userId, @Param("unreadOnly") boolean unreadOnly,
                                  @Param("cursor") Long cursor, @Param("limit") int limit);

    @Select("SELECT COUNT(*) FROM notifications WHERE user_id=#{userId} AND is_read=FALSE")
    long unreadCount(long userId);

    @Update("""
            UPDATE notifications SET is_read=TRUE,read_at=COALESCE(read_at,UTC_TIMESTAMP(6))
             WHERE id=#{notificationId} AND user_id=#{userId}
            """)
    int markRead(@Param("notificationId") long notificationId, @Param("userId") long userId);

    @Select("SELECT COUNT(*) FROM notifications WHERE id=#{notificationId} AND user_id=#{userId}")
    boolean exists(@Param("notificationId") long notificationId, @Param("userId") long userId);

    @Update("""
            UPDATE notifications SET is_read=TRUE,read_at=COALESCE(read_at,UTC_TIMESTAMP(6))
             WHERE user_id=#{userId} AND is_read=FALSE
            """)
    int markAllRead(long userId);

    @org.apache.ibatis.annotations.Insert("""
            INSERT INTO notifications(user_id,type,title,payload)
            VALUES(#{recipientId},'REPORT_FEATURED','你的周报被评为精华',
              JSON_OBJECT('reportId',CAST(#{reportId} AS CHAR)))
            """)
    int notifyFeatured(@Param("recipientId") long recipientId, @Param("reportId") long reportId);
}
