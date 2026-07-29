export type Id = string
export type ISODate = string
export type ISODateTime = string

export type UserRole = 'MEMBER' | 'LEADER' | 'ADMIN'
export type UserStatus = 'PENDING' | 'ACTIVE' | 'DISABLED'
export type Visibility = 'ALL' | 'DEPARTMENT' | 'PRIVATE'
export type DepartmentCode = 'TECH' | 'PR' | 'ACADEMIC' | 'OUTREACH' | 'OFFICE'
export type ReportScope = 'ALL_VISIBLE' | 'MY_REPORTS' | 'MY_FAVORITES'
export type ReportSort = 'LATEST' | 'HOT'
export type ViewTrigger = 'DWELL_3S' | 'SCROLL_HALF'
export type NotificationType =
  | 'REPORT_LIKED'
  | 'COMMENT_CREATED'
  | 'MENTIONED'
  | 'REPORT_REMINDER'
  | 'REPORT_FEATURED'
export type MediaMimeType = 'image/jpeg' | 'image/png' | 'image/webp'

export interface ApiResponse<T> {
  code: string
  message: string
  data: T
  requestId: string
}

export interface ApiErrorDetail {
  field?: string
  reason: string
}

export interface ApiErrorResponse extends ApiResponse<null> {
  details?: ApiErrorDetail[]
}

export type EmptyResponse = ApiResponse<null>

export interface CursorPage {
  nextCursor?: string | null
  hasMore: boolean
}

export interface CursorPageData<T> {
  items: T[]
  page: CursorPage
}

export interface CursorParams {
  cursor?: string
  limit?: number
}

export interface Department {
  id: Id
  code: DepartmentCode
  name: string
}

export interface UserSummary {
  id: Id
  name: string
  avatarUrl?: string | null
  department: Department
  role: UserRole
}

export interface SessionUser extends UserSummary {
  studentNo: string
  schoolEmail?: string | null
  status: UserStatus
  permissions: string[]
}

export interface SessionData {
  user: SessionUser
  accessExpiresAt: ISODateTime
}

export type SessionResponse = ApiResponse<SessionData>
export type DepartmentListResponse = ApiResponse<Department[]>
export type MemberListResponse = ApiResponse<CursorPageData<UserSummary>>

export interface LoginRequest {
  studentNo: string
  password: string
  rememberMe: boolean
}

export interface RegisterRequest {
  name: string
  studentNo: string
  departmentId: Id
  schoolEmail?: string | null
  password: string
}

export interface ForgotPasswordRequest {
  studentNo: string
}

export interface ResetPasswordRequest {
  token: string
  newPassword: string
}

export interface ListMembersParams extends CursorParams {
  departmentId?: Id
  q?: string
}

export type ListReportLikersParams = CursorParams
export type ListCommentsParams = CursorParams

export interface Profile extends SessionUser {
  bio?: string | null
  createdAt: ISODateTime
}

export type ProfileResponse = ApiResponse<Profile>

export interface UpdateProfileFields {
  name?: string
  schoolEmail?: string | null
  bio?: string | null
  avatarMediaId?: Id | null
}

export type RequireAtLeastOne<T> = {
  [K in keyof T]-?: Required<Pick<T, K>> & Partial<Omit<T, K>>
}[keyof T]

export type UpdateProfileRequest = RequireAtLeastOne<UpdateProfileFields>

export interface ReportSections {
  progress: string
  problem: string
  noBlock: boolean
  plan: string
  idea: string
}

export interface CreateReportRequest {
  weekStart: ISODate
  title: string
  departmentId: Id
  sections: ReportSections
  tags?: string[]
  visibility: Visibility
  mediaIds?: Id[]
}

export interface UpdateReportFields {
  weekStart?: ISODate
  title?: string
  departmentId?: Id
  sections?: ReportSections
  tags?: string[]
  visibility?: Visibility
  mediaIds?: Id[]
}

export type UpdateReportRequest = { version: number } & RequireAtLeastOne<UpdateReportFields>

export interface ReportCounts {
  viewUv: number
  likes: number
  comments: number
  favorites: number
}

export interface ViewerState {
  liked: boolean
  favorited: boolean
  favoriteGroupIds?: Id[]
  canInteract: boolean
}

export interface ReportSummary {
  id: Id
  title: string
  author: UserSummary
  department: Department
  weekYear: number
  weekNo: number
  weekStart: ISODate
  weekEnd: ISODate
  visibility: Visibility
  excerpt: string
  tags: string[]
  counts: ReportCounts
  viewerState: ViewerState
  publishedAt: ISODateTime
  editedAt?: ISODateTime | null
  pinned: boolean
  featured: boolean
}

export interface ReportPermissions {
  canEdit: boolean
  canDelete: boolean
  canPin: boolean
  canFeature: boolean
  canDeleteComments: boolean
}

export interface Media {
  id: Id
  url: string
  mimeType: MediaMimeType
  sizeBytes: number
  width: number
  height: number
  altText?: string | null
}

export interface ReportDetail extends ReportSummary {
  sections: ReportSections
  media: Media[]
  permissions: ReportPermissions
  version: number
  editCount: number
}

export type ReportResponse = ApiResponse<ReportDetail>
export type ReportListResponse = ApiResponse<CursorPageData<ReportSummary>>

export interface ListReportsParams extends CursorParams {
  departmentId?: Id
  weekYear?: number
  weekNo?: number
  tag?: string
  scope?: ReportScope
  sort?: ReportSort
  featuredOnly?: boolean
}

export interface ViewEventRequest {
  trigger: ViewTrigger
}

export interface ViewReceipt {
  counted: boolean
  currentViewUv: number
}

export type ViewReceiptResponse = ApiResponse<ViewReceipt>

export interface LikeState {
  liked: boolean
  likeCount: number
}

export type LikeStateResponse = ApiResponse<LikeState>

export interface CreateCommentRequest {
  parentId?: Id | null
  content: string
  mentionedUserIds?: Id[]
  anonymous?: boolean
}

export interface CommentReply {
  id: Id
  reportId: Id
  parentId: Id
  author?: UserSummary | null
  content: string
  anonymous: boolean
  authorReply: boolean
  deleted: boolean
  canDelete?: boolean
  createdAt: ISODateTime
}

export interface Comment {
  id: Id
  reportId: Id
  parentId?: Id | null
  author: UserSummary | null
  content: string
  anonymous: boolean
  authorReply: boolean
  deleted: boolean
  canDelete?: boolean
  createdAt: ISODateTime
  replies: CommentReply[]
}

export interface CommentPageData extends CursorPageData<Comment> {
  total: number
  anonymousCommentsEnabled: boolean
}

export type CommentResponse = ApiResponse<Comment>
export type CommentListResponse = ApiResponse<CommentPageData>

export interface FavoriteReportRequest {
  groupIds?: Id[]
}

export interface FavoriteState {
  favorited: boolean
  favoriteCount: number
  groupIds: Id[]
}

export type FavoriteStateResponse = ApiResponse<FavoriteState>

export interface FavoriteReport extends ReportSummary {
  favoritedAt: ISODateTime
  groupIds: Id[]
}

export interface ListFavoritesParams extends CursorParams {
  groupId?: Id
  q?: string
}

export type FavoriteListResponse = ApiResponse<CursorPageData<FavoriteReport>>

export interface FavoriteGroup {
  id: Id
  name: string
  itemCount: number
  createdAt: ISODateTime
  updatedAt: ISODateTime
}

export interface FavoriteGroupWriteRequest {
  name: string
}

export type FavoriteGroupResponse = ApiResponse<FavoriteGroup>
export type FavoriteGroupListResponse = ApiResponse<FavoriteGroup[]>

export interface Notification {
  id: Id
  type: NotificationType
  title: string
  read: boolean
  readAt?: ISODateTime | null
  createdAt: ISODateTime
  payload: Record<string, unknown>
}

export interface NotificationPageData extends CursorPageData<Notification> {
  unreadCount: number
}

export interface ListNotificationsParams extends CursorParams {
  unreadOnly?: boolean
}

export type NotificationListResponse = ApiResponse<NotificationPageData>

export interface UnreadCount {
  unreadCount: number
}

export type UnreadCountResponse = ApiResponse<UnreadCount>

export interface DashboardTopReport {
  report: ReportSummary
  interactionScore: number
}

export interface DepartmentDashboard {
  department: Department
  weekYear: number
  weekNo: number
  expectedMembers: number
  submittedMembers: number
  submissionRate: number
  averageViews: number
  interactionDistribution: {
    withInteraction: number
    withoutInteraction: number
  }
  topReports: DashboardTopReport[]
}

export interface DepartmentDashboardParams {
  weekYear: number
  weekNo: number
}

export type DepartmentDashboardResponse = ApiResponse<DepartmentDashboard>

export interface PersonalAnalytics {
  from: ISODate
  to: ISODate
  reports: number
  views: number
  likes: number
  comments: number
  favorites: number
}

export interface PersonalAnalyticsParams {
  from: ISODate
  to: ISODate
}

export type PersonalAnalyticsResponse = ApiResponse<PersonalAnalytics>

export interface AdminUser extends Profile {
  lastLoginAt?: ISODateTime | null
  failedLoginCount: number
  lockedUntil?: ISODateTime | null
  tokenVersion: number
}

export interface AdminListUsersParams extends CursorParams {
  departmentId?: Id
  role?: UserRole
  status?: UserStatus
  q?: string
}

export interface AdminUpdateUserFields {
  departmentId?: Id
  role?: UserRole
  status?: UserStatus
}

export type AdminUpdateUserRequest = RequireAtLeastOne<AdminUpdateUserFields>
export type AdminUserResponse = ApiResponse<AdminUser>
export type AdminUserListResponse = ApiResponse<CursorPageData<AdminUser>>

export interface SystemSettings {
  anonymousCommentsEnabled: boolean
  reportReminderEnabled: boolean
  reportReminderTime: string
}

export type UpdateSystemSettingsRequest = RequireAtLeastOne<Partial<SystemSettings>>
export type SystemSettingsResponse = ApiResponse<SystemSettings>
export type MediaResponse = ApiResponse<Media>

export interface IdempotentRequestOptions {
  idempotencyKey?: string
}

export interface UploadRequestOptions extends IdempotentRequestOptions {
  onProgress?: (percentage: number) => void
}
