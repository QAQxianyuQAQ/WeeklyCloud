package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.MediaAsset;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface MediaMapper {
    @Insert("""
            INSERT INTO media_assets(owner_id,oss_region,oss_bucket,object_key,original_name,mime_type,
              size_bytes,width,height,sha256,status,expires_at)
            VALUES(#{ownerId},#{ossRegion},#{ossBucket},#{objectKey},#{originalName},#{mimeType},
              #{sizeBytes},#{width},#{height},#{sha256},'TEMP',DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 24 HOUR))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(MediaAsset media);

    @Select("""
            SELECT id,owner_id,oss_region,oss_bucket,object_key,original_name,mime_type,size_bytes,
              width,height,sha256,status,expires_at FROM media_assets WHERE id=#{id}
            """)
    MediaAsset find(long id);

    @Select("""
            SELECT COUNT(*) FROM media_assets m WHERE m.id=#{mediaId} AND m.status<>'DELETED' AND (
              m.owner_id=#{userId}
              OR EXISTS(SELECT 1 FROM users avatar_owner WHERE avatar_owner.avatar_media_id=m.id)
              OR EXISTS(SELECT 1 FROM report_attachments ra JOIN reports r ON r.id=ra.report_id
                 WHERE ra.media_id=m.id AND r.status='PUBLISHED' AND (
                   r.author_id=#{userId} OR r.visibility='ALL'
                   OR (r.visibility='DEPARTMENT' AND (r.department_id=#{departmentId} OR #{role}='ADMIN'))
                 ))
            )
            """)
    boolean canAccess(@Param("mediaId") long mediaId, @Param("userId") long userId,
                      @Param("departmentId") long departmentId, @Param("role") String role);

    @Update("""
            UPDATE media_assets SET status='DELETED',expires_at=NULL
             WHERE id=#{mediaId} AND owner_id=#{userId} AND status='TEMP'
            """)
    int markDeleted(@Param("mediaId") long mediaId, @Param("userId") long userId);
}
