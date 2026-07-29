package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.RefreshTokenRecord;
import com.QAQxianyuQAQ.www.entity.UserAccount;
import java.time.Instant;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface IdentityMapper {
    String USER_COLUMNS = """
            u.id, u.student_no, u.name, u.school_email, u.department_id,
            d.code AS department_code, d.name AS department_name,
            u.role, u.status, u.password_hash, u.bio, u.avatar_media_id,
            u.failed_login_count, u.locked_until, u.token_version,
            u.last_login_at, u.created_at
            """;

    @Select("SELECT " + USER_COLUMNS + " FROM users u JOIN departments d ON d.id=u.department_id " +
            "WHERE u.student_no=#{studentNo}")
    UserAccount findByStudentNo(String studentNo);

    @Select("SELECT " + USER_COLUMNS + " FROM users u JOIN departments d ON d.id=u.department_id " +
            "WHERE u.id=#{id}")
    UserAccount findById(long id);

    @Select("SELECT COUNT(*) FROM departments WHERE id=#{id} AND is_active=TRUE")
    boolean activeDepartmentExists(long id);

    @Insert("""
            INSERT INTO users(student_no,name,school_email,department_id,role,status,password_hash)
            VALUES(#{studentNo},#{name},#{schoolEmail},#{departmentId},'MEMBER','ACTIVE',#{passwordHash})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertUser(UserAccount user);

    @Update("""
            UPDATE users
               SET failed_login_count=LEAST(failed_login_count+1,5),
                   locked_until=CASE WHEN failed_login_count+1 >= 5
                                     THEN DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 10 MINUTE)
                                     ELSE locked_until END
             WHERE id=#{id}
            """)
    int recordLoginFailure(long id);

    @Update("UPDATE users SET failed_login_count=0,locked_until=NULL,last_login_at=UTC_TIMESTAMP(6) WHERE id=#{id}")
    int recordLoginSuccess(long id);

    @Insert("""
            INSERT INTO auth_refresh_tokens(user_id,family_id,token_hash,remember_me,expires_at,user_agent_hash)
            VALUES(#{token.userId},#{token.familyId},#{token.tokenHash},#{token.rememberMe},
                   #{token.expiresAt},#{userAgentHash})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "token.id")
    int insertRefreshToken(@Param("token") RefreshTokenRecord token, @Param("userAgentHash") String userAgentHash);

    @Select("""
            SELECT id,user_id,family_id,token_hash,remember_me,expires_at,revoked_at,replaced_by_id
              FROM auth_refresh_tokens WHERE token_hash=#{hash} FOR UPDATE
            """)
    RefreshTokenRecord lockRefreshToken(String hash);

    @Update("""
            UPDATE auth_refresh_tokens
               SET revoked_at=UTC_TIMESTAMP(6),revoke_reason=#{reason},last_used_at=UTC_TIMESTAMP(6),
                   replaced_by_id=#{replacementId}
             WHERE id=#{id} AND revoked_at IS NULL
            """)
    int revokeRefreshToken(@Param("id") long id, @Param("reason") String reason,
                           @Param("replacementId") Long replacementId);

    @Update("""
            UPDATE auth_refresh_tokens SET revoked_at=UTC_TIMESTAMP(6),revoke_reason=#{reason}
             WHERE family_id=#{familyId} AND revoked_at IS NULL
            """)
    int revokeRefreshFamily(@Param("familyId") String familyId, @Param("reason") String reason);

    @Update("""
            UPDATE auth_refresh_tokens SET revoked_at=UTC_TIMESTAMP(6),revoke_reason=#{reason}
             WHERE user_id=#{userId} AND revoked_at IS NULL
            """)
    int revokeAllUserRefreshTokens(@Param("userId") long userId, @Param("reason") String reason);

    @Insert("""
            INSERT INTO password_reset_tokens(user_id,token_hash,expires_at)
            VALUES(#{userId},#{tokenHash},#{expiresAt})
            """)
    int insertPasswordReset(@Param("userId") long userId, @Param("tokenHash") String tokenHash,
                            @Param("expiresAt") Instant expiresAt);

    @Select("""
            SELECT user_id FROM password_reset_tokens
             WHERE token_hash=#{hash} AND used_at IS NULL AND expires_at>UTC_TIMESTAMP(6) FOR UPDATE
            """)
    Long lockValidPasswordReset(String hash);

    @Update("UPDATE password_reset_tokens SET used_at=UTC_TIMESTAMP(6) WHERE token_hash=#{hash} AND used_at IS NULL")
    int consumePasswordReset(String hash);

    @Update("""
            UPDATE users SET password_hash=#{passwordHash},password_changed_at=UTC_TIMESTAMP(6),
                   token_version=token_version+1,failed_login_count=0,locked_until=NULL
             WHERE id=#{userId}
            """)
    int updatePassword(@Param("userId") long userId, @Param("passwordHash") String passwordHash);
}
