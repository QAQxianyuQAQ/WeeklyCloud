package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.UserAccount;
import com.QAQxianyuQAQ.www.entity.Department;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface OrganizationMapper {
    @Select("SELECT id,code,name FROM departments WHERE is_active=TRUE ORDER BY sort_order,id")
    List<Department> listDepartments();

    @Select("SELECT id,code,name FROM departments WHERE id=#{id} AND is_active=TRUE")
    Department findDepartment(long id);

    @Select("""
            <script>
            SELECT u.id,u.student_no,u.name,u.school_email,u.department_id,
                   d.code AS department_code,d.name AS department_name,
                   u.role,u.status,u.bio,u.avatar_media_id,u.created_at
              FROM users u JOIN departments d ON d.id=u.department_id
             WHERE u.status='ACTIVE' AND u.department_id=#{departmentId}
             <if test='q != null and q != ""'>
               AND (u.name LIKE CONCAT(#{q},'%') OR u.student_no LIKE CONCAT(UPPER(#{q}),'%'))
             </if>
             <if test='cursor != null'>AND u.id &lt; #{cursor}</if>
             ORDER BY u.id DESC LIMIT #{limit}
            </script>
            """)
    List<UserAccount> listMembers(@Param("departmentId") long departmentId, @Param("q") String q,
                                  @Param("cursor") Long cursor, @Param("limit") int limit);

    @Update("""
            <script>
            UPDATE users
            <set>
              <if test='name != null'>name=#{name},</if>
              <if test='emailSet'>school_email=#{schoolEmail},</if>
              <if test='bioSet'>bio=#{bio},</if>
              <if test='avatarSet'>avatar_media_id=#{avatarMediaId},</if>
            </set>
            WHERE id=#{userId}
            </script>
            """)
    int updateProfile(@Param("userId") long userId, @Param("name") String name,
                      @Param("schoolEmail") String schoolEmail, @Param("emailSet") boolean emailSet,
                      @Param("bio") String bio, @Param("bioSet") boolean bioSet,
                      @Param("avatarMediaId") Long avatarMediaId, @Param("avatarSet") boolean avatarSet);

    @Select("""
            SELECT COUNT(*) FROM media_assets
             WHERE id=#{mediaId} AND owner_id=#{userId} AND status IN ('TEMP','BOUND')
            """)
    boolean ownedMediaExists(@Param("mediaId") long mediaId, @Param("userId") long userId);

    @Update("UPDATE media_assets SET status='BOUND',expires_at=NULL WHERE id=#{mediaId} AND owner_id=#{userId}")
    int bindAvatar(@Param("mediaId") long mediaId, @Param("userId") long userId);
}
