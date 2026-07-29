package com.QAQxianyuQAQ.www.mapper;

import com.QAQxianyuQAQ.www.entity.MediaAsset;
import com.QAQxianyuQAQ.www.entity.ReportRecord;
import com.QAQxianyuQAQ.www.entity.ReportTagRow;
import com.QAQxianyuQAQ.www.entity.ReportWrite;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReportMapper {
    List<ReportRecord> listReports(@Param("userId") long userId,
                                   @Param("userDepartmentId") long userDepartmentId,
                                   @Param("userRole") String userRole,
                                   @Param("departmentId") Long departmentId,
                                   @Param("weekYear") Integer weekYear,
                                   @Param("weekNo") Integer weekNo,
                                   @Param("tag") String tag,
                                   @Param("scope") String scope,
                                   @Param("sort") String sort,
                                   @Param("featuredOnly") boolean featuredOnly,
                                   @Param("cursor") Long cursor,
                                   @Param("limit") int limit);

    List<ReportRecord> listFavoriteReports(@Param("userId") long userId,
                                           @Param("userDepartmentId") long userDepartmentId,
                                           @Param("userRole") String userRole,
                                           @Param("groupId") Long groupId,
                                           @Param("q") String q,
                                           @Param("cursor") Long cursor,
                                           @Param("limit") int limit);

    ReportRecord findVisible(@Param("reportId") long reportId, @Param("userId") long userId,
                             @Param("userDepartmentId") long userDepartmentId,
                             @Param("userRole") String userRole);

    ReportRecord findOwned(@Param("reportId") long reportId, @Param("userId") long userId);

    int activeReportForWeek(@Param("authorId") long authorId, @Param("weekYear") int weekYear,
                            @Param("weekNo") int weekNo, @Param("excludeId") Long excludeId);

    int insertReport(ReportWrite report);

    int insertRevision(@Param("report") ReportRecord report, @Param("editorId") long editorId,
                       @Param("tagsJson") String tagsJson);

    int updateReport(ReportWrite report);

    int softDelete(@Param("reportId") long reportId, @Param("userId") long userId);

    boolean ownedReportExists(@Param("reportId") long reportId, @Param("userId") long userId);

    List<ReportTagRow> listTags(@Param("reportIds") List<Long> reportIds);

    int insertTag(@Param("name") String name, @Param("normalizedName") String normalizedName);

    Long findTagId(String normalizedName);

    int attachTag(@Param("reportId") long reportId, @Param("tagId") long tagId);

    int deleteReportTags(long reportId);

    List<Long> listFavoriteGroupIds(@Param("reportId") long reportId, @Param("userId") long userId);

    List<MediaAsset> listMedia(long reportId);

    int countOwnedTemporaryMedia(@Param("mediaIds") List<Long> mediaIds, @Param("userId") long userId);

    int deleteAttachments(long reportId);

    int attachMedia(@Param("reportId") long reportId, @Param("mediaId") long mediaId,
                    @Param("position") int position);

    Instant lockViewDedup(@Param("reportId") long reportId, @Param("userId") long userId);

    int insertViewDedup(@Param("reportId") long reportId, @Param("userId") long userId,
                        @Param("viewedAt") Instant viewedAt);

    int updateViewDedup(@Param("reportId") long reportId, @Param("userId") long userId,
                        @Param("viewedAt") Instant viewedAt);

    int insertViewEvent(@Param("eventId") String eventId, @Param("reportId") long reportId,
                        @Param("userId") long userId, @Param("trigger") String trigger,
                        @Param("viewedAt") Instant viewedAt);

    int incrementView(long reportId);

    long viewCount(long reportId);

    int setPinned(@Param("reportId") long reportId, @Param("actorId") long actorId,
                  @Param("pinned") boolean pinned);

    int setFeatured(@Param("reportId") long reportId, @Param("actorId") long actorId,
                    @Param("featured") boolean featured);
}
