package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.CommentRecord;
import com.QAQxianyuQAQ.www.entity.FavoriteGroupRecord;
import com.QAQxianyuQAQ.www.entity.UserAccount;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface EngagementMapper {
    int insertLike(@Param("reportId") long reportId, @Param("userId") long userId);
    int deleteLike(@Param("reportId") long reportId, @Param("userId") long userId);
    long likeCount(long reportId);
    List<UserAccount> listLikers(@Param("reportId") long reportId, @Param("cursor") Long cursor,
                                 @Param("limit") int limit);

    List<CommentRecord> listRootComments(@Param("reportId") long reportId, @Param("cursor") Long cursor,
                                         @Param("limit") int limit);
    List<CommentRecord> listReplies(@Param("rootIds") List<Long> rootIds);
    CommentRecord findComment(long commentId);
    int recentDuplicateComment(@Param("userId") long userId, @Param("reportId") long reportId,
                               @Param("normalizedHash") String normalizedHash);
    int insertComment(CommentRecord comment);
    int insertMention(@Param("commentId") long commentId, @Param("mentionedUserId") long mentionedUserId);
    int countMentionableUsers(@Param("userIds") List<Long> userIds, @Param("departmentId") long departmentId);
    int softDeleteComment(@Param("commentId") long commentId, @Param("actorId") long actorId);
    int insertCommentAudit(@Param("comment") CommentRecord comment, @Param("actorId") long actorId,
                           @Param("requestId") String requestId);
    boolean anonymousCommentsEnabled();

    int insertFavorite(@Param("reportId") long reportId, @Param("userId") long userId);
    int deleteFavorite(@Param("reportId") long reportId, @Param("userId") long userId);
    long favoriteCount(long reportId);
    boolean favoriteExists(@Param("reportId") long reportId, @Param("userId") long userId);
    int countOwnedGroups(@Param("groupIds") List<Long> groupIds, @Param("userId") long userId);
    int addToGroup(@Param("groupId") long groupId, @Param("reportId") long reportId,
                   @Param("userId") long userId);
    int removeFromGroup(@Param("groupId") long groupId, @Param("reportId") long reportId,
                        @Param("userId") long userId);
    List<Long> favoriteGroupIds(@Param("reportId") long reportId, @Param("userId") long userId);

    List<FavoriteGroupRecord> listGroups(long userId);
    FavoriteGroupRecord findGroup(@Param("groupId") long groupId, @Param("userId") long userId);
    int insertGroup(FavoriteGroupRecord group);
    int updateGroup(@Param("groupId") long groupId, @Param("userId") long userId, @Param("name") String name);
    int deleteGroup(@Param("groupId") long groupId, @Param("userId") long userId);

    int notifyLike(@Param("recipientId") long recipientId, @Param("reportId") long reportId);
    int notifyComment(@Param("recipientId") long recipientId, @Param("reportId") long reportId,
                      @Param("commentId") long commentId);
    int notifyMention(@Param("recipientId") long recipientId, @Param("reportId") long reportId,
                      @Param("commentId") long commentId);
}
