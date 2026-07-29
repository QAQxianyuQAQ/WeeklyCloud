import type { AxiosRequestConfig } from 'axios'

import { emptyResponse, http, responseData } from './client'
import { createUuid } from '@/utils/uuid'
import type {
  ApiResponse,
  AdminListUsersParams,
  AdminUpdateUserRequest,
  AdminUser,
  Comment,
  CommentPageData,
  CreateCommentRequest,
  CreateReportRequest,
  CursorPageData,
  Department,
  DepartmentDashboard,
  DepartmentDashboardParams,
  FavoriteGroup,
  FavoriteGroupWriteRequest,
  FavoriteReport,
  FavoriteReportRequest,
  FavoriteState,
  ForgotPasswordRequest,
  Id,
  IdempotentRequestOptions,
  UploadRequestOptions,
  LikeState,
  ListFavoritesParams,
  ListCommentsParams,
  ListMembersParams,
  ListNotificationsParams,
  ListReportLikersParams,
  ListReportsParams,
  LoginRequest,
  Media,
  NotificationPageData,
  PersonalAnalytics,
  PersonalAnalyticsParams,
  Profile,
  RegisterRequest,
  ReportDetail,
  ReportSummary,
  ResetPasswordRequest,
  SessionData,
  UnreadCount,
  UpdateProfileRequest,
  UpdateSystemSettingsRequest,
  UpdateReportRequest,
  UserSummary,
  SystemSettings,
  ViewEventRequest,
  ViewReceipt,
} from './types'

function resourceId(id: Id): string {
  return encodeURIComponent(id)
}

function idempotencyConfig(options: IdempotentRequestOptions = {}): AxiosRequestConfig {
  const idempotencyKey = options.idempotencyKey ?? createUuid()
  return { headers: { 'Idempotency-Key': idempotencyKey } }
}

export function register(request: RegisterRequest): Promise<SessionData> {
  return responseData(http.post<ApiResponse<SessionData>>('/auth/register', request, {
    skipAuthRefresh: true,
  }))
}

export function login(request: LoginRequest): Promise<SessionData> {
  return responseData(http.post<ApiResponse<SessionData>>('/auth/login', request, {
    skipAuthRefresh: true,
  }))
}

export function refreshSession(): Promise<SessionData> {
  return responseData(http.post<ApiResponse<SessionData>>('/auth/refresh', undefined, {
    skipAuthRefresh: true,
  }))
}

export function logout(): Promise<void> {
  return emptyResponse(http.post<ApiResponse<null>>('/auth/logout', undefined, {
    skipAuthRefresh: true,
  }))
}

export function getSession(): Promise<SessionData> {
  return responseData(http.get<ApiResponse<SessionData>>('/auth/session'))
}

export function forgotPassword(request: ForgotPasswordRequest): Promise<void> {
  return emptyResponse(http.post<ApiResponse<null>>('/auth/forgot-password', request, {
    skipAuthRefresh: true,
  }))
}

export function resetPassword(request: ResetPasswordRequest): Promise<void> {
  return emptyResponse(http.post<ApiResponse<null>>('/auth/reset-password', request, {
    skipAuthRefresh: true,
  }))
}

export function listDepartments(): Promise<Department[]> {
  return responseData(http.get<ApiResponse<Department[]>>('/departments'))
}

export function listMembers(params: ListMembersParams = {}): Promise<CursorPageData<UserSummary>> {
  return responseData(http.get<ApiResponse<CursorPageData<UserSummary>>>('/members', { params }))
}

export function getMyProfile(): Promise<Profile> {
  return responseData(http.get<ApiResponse<Profile>>('/me/profile'))
}

export function updateMyProfile(request: UpdateProfileRequest): Promise<Profile> {
  return responseData(http.patch<ApiResponse<Profile>>('/me/profile', request))
}

export function listReports(params: ListReportsParams = {}): Promise<CursorPageData<ReportSummary>> {
  return responseData(http.get<ApiResponse<CursorPageData<ReportSummary>>>('/reports', { params }))
}

export function createReport(request: CreateReportRequest): Promise<ReportDetail> {
  return responseData(http.post<ApiResponse<ReportDetail>>('/reports', request))
}

export function getReport(reportId: Id): Promise<ReportDetail> {
  return responseData(http.get<ApiResponse<ReportDetail>>(`/reports/${resourceId(reportId)}`))
}

export function updateReport(reportId: Id, request: UpdateReportRequest): Promise<ReportDetail> {
  return responseData(http.patch<ApiResponse<ReportDetail>>(`/reports/${resourceId(reportId)}`, request))
}

export function deleteReport(reportId: Id): Promise<void> {
  return emptyResponse(http.delete<ApiResponse<null>>(`/reports/${resourceId(reportId)}`))
}

export function recordReportView(reportId: Id, request: ViewEventRequest): Promise<ViewReceipt> {
  return responseData(http.post<ApiResponse<ViewReceipt>>(
    `/reports/${resourceId(reportId)}/view-events`,
    request,
  ))
}

export function pinReport(reportId: Id): Promise<ReportDetail> {
  return responseData(http.put<ApiResponse<ReportDetail>>(`/reports/${resourceId(reportId)}/pin`))
}

export function unpinReport(reportId: Id): Promise<ReportDetail> {
  return responseData(http.delete<ApiResponse<ReportDetail>>(`/reports/${resourceId(reportId)}/pin`))
}

export function featureReport(reportId: Id): Promise<ReportDetail> {
  return responseData(http.put<ApiResponse<ReportDetail>>(`/reports/${resourceId(reportId)}/feature`))
}

export function unfeatureReport(reportId: Id): Promise<ReportDetail> {
  return responseData(http.delete<ApiResponse<ReportDetail>>(`/reports/${resourceId(reportId)}/feature`))
}

export function likeReport(reportId: Id): Promise<LikeState> {
  return responseData(http.put<ApiResponse<LikeState>>(`/reports/${resourceId(reportId)}/like`))
}

export function unlikeReport(reportId: Id): Promise<LikeState> {
  return responseData(http.delete<ApiResponse<LikeState>>(`/reports/${resourceId(reportId)}/like`))
}

export function listReportLikers(
  reportId: Id,
  params: ListReportLikersParams = {},
): Promise<CursorPageData<UserSummary>> {
  return responseData(http.get<ApiResponse<CursorPageData<UserSummary>>>(
    `/reports/${resourceId(reportId)}/likers`,
    { params },
  ))
}

export function listComments(
  reportId: Id,
  params: ListCommentsParams = {},
): Promise<CommentPageData> {
  return responseData(http.get<ApiResponse<CommentPageData>>(
    `/reports/${resourceId(reportId)}/comments`,
    { params },
  ))
}

export function createComment(
  reportId: Id,
  request: CreateCommentRequest,
  options: IdempotentRequestOptions = {},
): Promise<Comment> {
  return responseData(http.post<ApiResponse<Comment>>(
    `/reports/${resourceId(reportId)}/comments`,
    request,
    idempotencyConfig(options),
  ))
}

export function deleteComment(commentId: Id): Promise<void> {
  return emptyResponse(http.delete<ApiResponse<null>>(`/comments/${resourceId(commentId)}`))
}

export function favoriteReport(
  reportId: Id,
  request?: FavoriteReportRequest,
): Promise<FavoriteState> {
  return responseData(http.put<ApiResponse<FavoriteState>>(
    `/reports/${resourceId(reportId)}/favorite`,
    request,
  ))
}

export function unfavoriteReport(reportId: Id): Promise<FavoriteState> {
  return responseData(http.delete<ApiResponse<FavoriteState>>(
    `/reports/${resourceId(reportId)}/favorite`,
  ))
}

export function listFavorites(
  params: ListFavoritesParams = {},
): Promise<CursorPageData<FavoriteReport>> {
  return responseData(http.get<ApiResponse<CursorPageData<FavoriteReport>>>('/favorites', { params }))
}

export function listFavoriteGroups(): Promise<FavoriteGroup[]> {
  return responseData(http.get<ApiResponse<FavoriteGroup[]>>('/favorite-groups'))
}

export function createFavoriteGroup(request: FavoriteGroupWriteRequest): Promise<FavoriteGroup> {
  return responseData(http.post<ApiResponse<FavoriteGroup>>('/favorite-groups', request))
}

export function updateFavoriteGroup(
  groupId: Id,
  request: FavoriteGroupWriteRequest,
): Promise<FavoriteGroup> {
  return responseData(http.patch<ApiResponse<FavoriteGroup>>(
    `/favorite-groups/${resourceId(groupId)}`,
    request,
  ))
}

export function deleteFavoriteGroup(groupId: Id): Promise<void> {
  return emptyResponse(http.delete<ApiResponse<null>>(`/favorite-groups/${resourceId(groupId)}`))
}

export function addReportToFavoriteGroup(groupId: Id, reportId: Id): Promise<FavoriteState> {
  return responseData(http.put<ApiResponse<FavoriteState>>(
    `/favorite-groups/${resourceId(groupId)}/reports/${resourceId(reportId)}`,
  ))
}

export function removeReportFromFavoriteGroup(groupId: Id, reportId: Id): Promise<FavoriteState> {
  return responseData(http.delete<ApiResponse<FavoriteState>>(
    `/favorite-groups/${resourceId(groupId)}/reports/${resourceId(reportId)}`,
  ))
}

export function listNotifications(
  params: ListNotificationsParams = {},
): Promise<NotificationPageData> {
  return responseData(http.get<ApiResponse<NotificationPageData>>('/notifications', { params }))
}

export function getUnreadNotificationCount(): Promise<UnreadCount> {
  return responseData(http.get<ApiResponse<UnreadCount>>('/notifications/unread-count'))
}

export function markNotificationRead(notificationId: Id): Promise<void> {
  return emptyResponse(http.put<ApiResponse<null>>(
    `/notifications/${resourceId(notificationId)}/read`,
  ))
}

export function markAllNotificationsRead(): Promise<void> {
  return emptyResponse(http.put<ApiResponse<null>>('/notifications/read-all'))
}

export function getDepartmentDashboard(
  departmentId: Id,
  params: DepartmentDashboardParams,
): Promise<DepartmentDashboard> {
  return responseData(http.get<ApiResponse<DepartmentDashboard>>(
    `/analytics/departments/${resourceId(departmentId)}`,
    { params },
  ))
}

export function getMyAnalytics(params: PersonalAnalyticsParams): Promise<PersonalAnalytics> {
  return responseData(http.get<ApiResponse<PersonalAnalytics>>('/analytics/me', { params }))
}

export function adminListUsers(
  params: AdminListUsersParams = {},
): Promise<CursorPageData<AdminUser>> {
  return responseData(http.get<ApiResponse<CursorPageData<AdminUser>>>('/admin/users', { params }))
}

export function adminUpdateUser(
  userId: Id,
  request: AdminUpdateUserRequest,
): Promise<AdminUser> {
  return responseData(http.patch<ApiResponse<AdminUser>>(
    `/admin/users/${resourceId(userId)}`,
    request,
  ))
}

export function getSystemSettings(): Promise<SystemSettings> {
  return responseData(http.get<ApiResponse<SystemSettings>>('/admin/settings'))
}

export function updateSystemSettings(
  request: UpdateSystemSettingsRequest,
): Promise<SystemSettings> {
  return responseData(http.patch<ApiResponse<SystemSettings>>('/admin/settings', request))
}

export function uploadReportImage(
  file: File,
  options: UploadRequestOptions = {},
): Promise<Media> {
  const formData = new FormData()
  formData.append('file', file)
  return responseData(http.post<ApiResponse<Media>>(
    '/media/images',
    formData,
    {
      ...idempotencyConfig(options),
      onUploadProgress: options.onProgress
        ? (event) => {
            if (event.total) options.onProgress?.(Math.min(100, Math.round((event.loaded / event.total) * 100)))
          }
        : undefined,
    },
  ))
}

export function getMediaContent(mediaId: Id): string {
  return http.getUri({ url: `/media/${resourceId(mediaId)}/content` })
}

export const getMediaContentUrl = getMediaContent

export function deleteTemporaryMedia(mediaId: Id): Promise<void> {
  return emptyResponse(http.delete<ApiResponse<null>>(`/media/${resourceId(mediaId)}`))
}

export const authApi = {
  register,
  login,
  refreshSession,
  logout,
  getSession,
  forgotPassword,
  resetPassword,
} as const

export const departmentsApi = {
  list: listDepartments,
  listMembers,
  getMyProfile,
  updateMyProfile,
} as const

export const profileApi = {
  get: getMyProfile,
  update: updateMyProfile,
} as const

export const reportsApi = {
  list: listReports,
  create: createReport,
  get: getReport,
  update: updateReport,
  remove: deleteReport,
  recordView: recordReportView,
  pin: pinReport,
  unpin: unpinReport,
  feature: featureReport,
  unfeature: unfeatureReport,
} as const

export const commentsApi = {
  list: listComments,
  create: createComment,
  remove: deleteComment,
} as const

export const engagementApi = {
  like: likeReport,
  unlike: unlikeReport,
  listLikers: listReportLikers,
  listComments,
  createComment,
  deleteComment,
} as const

export const favoritesApi = {
  favorite: favoriteReport,
  unfavorite: unfavoriteReport,
  list: listFavorites,
  listGroups: listFavoriteGroups,
  createGroup: createFavoriteGroup,
  updateGroup: updateFavoriteGroup,
  deleteGroup: deleteFavoriteGroup,
  addToGroup: addReportToFavoriteGroup,
  removeFromGroup: removeReportFromFavoriteGroup,
} as const

export const notificationsApi = {
  list: listNotifications,
  getUnreadCount: getUnreadNotificationCount,
  markRead: markNotificationRead,
  markAllRead: markAllNotificationsRead,
} as const

export const analyticsApi = {
  getDepartmentDashboard,
  getMyAnalytics,
} as const

export const adminApi = {
  listUsers: adminListUsers,
  updateUser: adminUpdateUser,
  getSettings: getSystemSettings,
  updateSettings: updateSystemSettings,
} as const

export const mediaApi = {
  uploadImage: uploadReportImage,
  contentUrl: getMediaContent,
  remove: deleteTemporaryMedia,
} as const
