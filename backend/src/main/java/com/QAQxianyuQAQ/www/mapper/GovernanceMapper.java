package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.UserAccount;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface GovernanceMapper {
    List<UserAccount> listUsers(@Param("departmentId") Long departmentId, @Param("role") String role,
                                @Param("status") String status, @Param("q") String q,
                                @Param("cursor") Long cursor, @Param("limit") int limit);
    int updateUser(@Param("userId") long userId, @Param("departmentId") Long departmentId,
                   @Param("role") String role, @Param("status") String status);
    int insertUserAudit(@Param("actorId") long actorId, @Param("targetId") long targetId,
                        @Param("requestId") String requestId);

    String setting(String key);
    int updateSetting(@Param("key") String key, @Param("jsonValue") String jsonValue,
                      @Param("actorId") long actorId);
}
