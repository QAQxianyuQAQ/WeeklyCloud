import axios, {
  AxiosError,
  AxiosHeaders,
  type AxiosAdapter,
  type AxiosInstance,
  type AxiosRequestConfig,
  type AxiosResponse,
} from 'axios'

import type { ApiErrorDetail, ApiErrorResponse, ApiResponse, SessionData } from './types'

declare module 'axios' {
  interface AxiosRequestConfig<D = any> {
    skipAuthRefresh?: boolean
  }

  interface InternalAxiosRequestConfig<D = any> {
    skipAuthRefresh?: boolean
    _authRetry?: boolean
    _authGeneration?: number
  }
}

export const CSRF_COOKIE_NAME = 'sacc_csrf'
export const SESSION_EXPIRED_EVENT = 'sacc:session-expired'
export const SESSION_REFRESHED_EVENT = 'sacc:session-refreshed'
export const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api/v1').replace(/\/+$/, '')

const MUTATING_METHODS = new Set(['POST', 'PUT', 'PATCH', 'DELETE'])

export interface ApiErrorOptions {
  message: string
  code: string
  status?: number
  requestId?: string
  details?: ApiErrorDetail[]
  data?: unknown
}

export class ApiError extends Error {
  readonly code: string
  readonly status?: number
  readonly requestId?: string
  readonly details: ApiErrorDetail[]
  readonly data?: unknown

  constructor(options: ApiErrorOptions) {
    super(options.message)
    this.name = 'ApiError'
    this.code = options.code
    this.status = options.status
    this.requestId = options.requestId
    this.details = options.details ?? []
    this.data = options.data
    Object.setPrototypeOf(this, new.target.prototype)
  }
}

export type CookieReader = (name: string) => string | undefined

export interface CreateHttpClientOptions {
  baseURL?: string
  adapter?: AxiosAdapter
  readCookie?: CookieReader
}

export function readBrowserCookie(name: string): string | undefined {
  if (typeof document === 'undefined') return undefined

  const prefix = `${name}=`
  const match = document.cookie
    .split(';')
    .map((cookie) => cookie.trim())
    .find((cookie) => cookie.startsWith(prefix))

  if (!match) return undefined
  const value = match.slice(prefix.length)
  try {
    return decodeURIComponent(value)
  } catch {
    return value
  }
}

function clientConfig(options: CreateHttpClientOptions): AxiosRequestConfig {
  return {
    baseURL: (options.baseURL ?? API_BASE_URL).replace(/\/+$/, ''),
    withCredentials: true,
    ...(options.adapter ? { adapter: options.adapter } : {}),
  }
}

function refreshRequestHeaders(readCookie: CookieReader): AxiosHeaders {
  const headers = new AxiosHeaders()
  const csrfToken = readCookie(CSRF_COOKIE_NAME)
  if (csrfToken) headers.set('X-CSRF-Token', csrfToken)
  return headers
}

function isRefreshRequest(url?: string): boolean {
  return /\/auth\/refresh\/?$/.test((url ?? '').split(/[?#]/, 1)[0])
}

function isSessionProbe(url?: string): boolean {
  return /\/auth\/session\/?$/.test((url ?? '').split(/[?#]/, 1)[0])
}

function notifySessionExpired(): void {
  if (typeof window !== 'undefined') window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT))
}

function notifySessionRefreshed(session: SessionData): void {
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent<SessionData>(SESSION_REFRESHED_EVENT, { detail: session }))
  }
}

function changesSession(url?: string): boolean {
  return /\/auth\/(?:register|login|refresh|logout)\/?$/.test((url ?? '').split(/[?#]/, 1)[0])
}

function isErrorResponse(value: unknown): value is ApiErrorResponse {
  if (typeof value !== 'object' || value === null) return false
  const candidate = value as Partial<ApiErrorResponse>
  return typeof candidate.code === 'string' && typeof candidate.message === 'string'
}

function statusMessage(status?: number): string {
  if (status === 401) return '请先登录'
  if (status === 403) return '无权执行此操作'
  if (status === 404) return '资源不存在'
  if (status === 409) return '数据已发生变化，请刷新后重试'
  if (status === 429) return '操作过于频繁，请稍后重试'
  if (status && status >= 500) return '服务暂时不可用'
  return '请求失败'
}

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error

  if (!axios.isAxiosError(error)) {
    return new ApiError({
      code: 'UNKNOWN_ERROR',
      message: error instanceof Error ? error.message : '请求失败',
    })
  }

  const axiosError = error as AxiosError<unknown>
  const status = axiosError.response?.status
  const responseData = axiosError.response?.data
  const payload = isErrorResponse(responseData) ? responseData : undefined
  const requestIdHeader = axiosError.response?.headers?.['x-request-id']
  const requestId = payload?.requestId
    ?? (typeof requestIdHeader === 'string' ? requestIdHeader : undefined)

  if (!axiosError.response) {
    const timeout = axiosError.code === AxiosError.ECONNABORTED || axiosError.code === AxiosError.ETIMEDOUT
    const canceled = axiosError.code === AxiosError.ERR_CANCELED
    return new ApiError({
      code: timeout ? 'REQUEST_TIMEOUT' : canceled ? 'REQUEST_CANCELED' : 'NETWORK_ERROR',
      message: timeout
        ? '请求超时，请稍后重试'
        : canceled
          ? '请求已取消'
          : '网络连接失败，请检查网络后重试',
    })
  }

  return new ApiError({
    code: payload?.code ?? (status ? `HTTP_${status}` : 'HTTP_ERROR'),
    message: payload?.message ?? statusMessage(status),
    status,
    requestId,
    details: payload?.details,
    data: payload ? payload.data : responseData,
  })
}

export function createHttpClient(options: CreateHttpClientOptions = {}): AxiosInstance {
  const readCookie = options.readCookie ?? readBrowserCookie
  const config = clientConfig(options)
  const client = axios.create(config)
  const refreshClient = axios.create(config)
  let refreshPromise: Promise<void> | null = null
  let authGeneration = 0

  client.interceptors.request.use((request) => {
    request._authGeneration = authGeneration
    const method = request.method?.toUpperCase()
    if (!method || !MUTATING_METHODS.has(method)) return request

    const csrfToken = readCookie(CSRF_COOKIE_NAME)
    request.headers = AxiosHeaders.from(request.headers)
    if (csrfToken) request.headers.set('X-CSRF-Token', csrfToken)
    else request.headers.delete('X-CSRF-Token')
    return request
  })

  const refreshSession = async (): Promise<void> => {
    if (!refreshPromise) {
      refreshPromise = refreshClient
        .post<ApiResponse<SessionData>>('/auth/refresh', undefined, {
          headers: refreshRequestHeaders(readCookie),
          skipAuthRefresh: true,
        })
        .then((response) => {
          authGeneration += 1
          notifySessionRefreshed(response.data.data)
        })
    }

    const activeRefresh = refreshPromise
    try {
      await activeRefresh
    } catch (error) {
      throw toApiError(error)
    } finally {
      if (refreshPromise === activeRefresh) refreshPromise = null
    }
  }

  client.interceptors.response.use(
    (response) => {
      if (changesSession(response.config.url)) authGeneration += 1
      return response
    },
    async (error: unknown) => {
      if (!axios.isAxiosError(error)) throw toApiError(error)

      const request = error.config
      const canRefresh = error.response?.status === 401
        && request
        && !request.skipAuthRefresh
        && !request._authRetry
        && !isRefreshRequest(request.url)
        && Boolean(readCookie(CSRF_COOKIE_NAME))

      if (!canRefresh || !request) {
        if (
          error.response?.status === 401
          && request
          && !request.skipAuthRefresh
          && !isSessionProbe(request.url)
        ) notifySessionExpired()
        throw toApiError(error)
      }

      request._authRetry = true
      try {
        if (request._authGeneration === undefined || request._authGeneration === authGeneration) {
          await refreshSession()
        }
      } catch (refreshError) {
        notifySessionExpired()
        throw refreshError
      }
      return client.request(request)
    },
  )

  return client
}

export const http = createHttpClient()

export async function responseData<T>(
  request: Promise<AxiosResponse<ApiResponse<T>>>,
): Promise<T> {
  return (await request).data.data
}

export async function emptyResponse(
  request: Promise<AxiosResponse<ApiResponse<null>>>,
): Promise<void> {
  await request
}
