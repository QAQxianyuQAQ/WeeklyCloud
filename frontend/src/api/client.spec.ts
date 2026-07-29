import {
  AxiosError,
  AxiosHeaders,
  type AxiosAdapter,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { describe, expect, it, vi } from 'vitest'

import { ApiError, createHttpClient, SESSION_EXPIRED_EVENT } from './client'

function success<T>(
  config: InternalAxiosRequestConfig,
  data: T,
  status = 200,
): Promise<AxiosResponse<T>> {
  return Promise.resolve({
    config,
    data,
    headers: new AxiosHeaders(),
    status,
    statusText: 'OK',
  })
}

function failure(
  config: InternalAxiosRequestConfig,
  status: number,
  data: unknown,
): Promise<never> {
  const response: AxiosResponse = {
    config,
    data,
    headers: new AxiosHeaders(),
    status,
    statusText: 'Error',
  }
  return Promise.reject(new AxiosError(
    `Request failed with status ${status}`,
    AxiosError.ERR_BAD_RESPONSE,
    config,
    undefined,
    response,
  ))
}

describe('createHttpClient', () => {
  it('sends credentials and copies the CSRF cookie to mutating requests only', async () => {
    const requests: InternalAxiosRequestConfig[] = []
    const adapter: AxiosAdapter = (config) => {
      requests.push(config)
      return success(config, { code: 'OK', message: 'success', data: null, requestId: 'req-1' })
    }
    const client = createHttpClient({
      adapter,
      baseURL: '/api/v1/',
      readCookie: () => 'csrf-value',
    })

    await client.get('/reports')
    await client.post('/reports', {})

    expect(client.defaults.withCredentials).toBe(true)
    expect(client.defaults.baseURL).toBe('/api/v1')
    expect(AxiosHeaders.from(requests[0]?.headers).has('X-CSRF-Token')).toBe(false)
    expect(AxiosHeaders.from(requests[1]?.headers).get('X-CSRF-Token')).toBe('csrf-value')
  })

  it('coalesces concurrent 401 responses into one refresh and replays each request once', async () => {
    let authenticated = false
    let refreshCalls = 0
    const protectedCalls = new Map<string, number>()
    let releaseRefresh: () => void = () => undefined
    const refreshGate = new Promise<void>((resolve) => {
      releaseRefresh = () => resolve()
    })

    const adapter: AxiosAdapter = async (config) => {
      const url = config.url ?? ''
      if (url === '/auth/refresh') {
        refreshCalls += 1
        await refreshGate
        authenticated = true
        return success(config, { code: 'OK', message: 'success', data: {}, requestId: 'refresh' })
      }

      protectedCalls.set(url, (protectedCalls.get(url) ?? 0) + 1)
      if (!authenticated) {
        return failure(config, 401, {
          code: 'AUTH_REQUIRED',
          message: '请先登录',
          data: null,
          requestId: `first-${url}`,
        })
      }
      return success(config, { code: 'OK', message: 'success', data: url, requestId: `ok-${url}` })
    }

    const client = createHttpClient({ adapter, readCookie: () => 'csrf-value' })
    const reports = client.get('/reports')
    const notifications = client.get('/notifications')

    await vi.waitFor(() => expect(refreshCalls).toBe(1))
    releaseRefresh()
    await Promise.all([reports, notifications])

    expect(refreshCalls).toBe(1)
    expect(protectedCalls.get('/reports')).toBe(2)
    expect(protectedCalls.get('/notifications')).toBe(2)
  })

  it('uses the rotated CSRF cookie when replaying a mutating request', async () => {
    let csrfToken = 'old-token'
    let reportCalls = 0
    const seenTokens: Array<string | null> = []

    const adapter: AxiosAdapter = (config) => {
      const token = AxiosHeaders.from(config.headers).get('X-CSRF-Token')
      if (config.url === '/auth/refresh') {
        expect(token).toBe('old-token')
        csrfToken = 'new-token'
        return success(config, { code: 'OK', message: 'success', data: {}, requestId: 'refresh' })
      }

      reportCalls += 1
      seenTokens.push(typeof token === 'string' ? token : null)
      if (reportCalls === 1) {
        return failure(config, 401, {
          code: 'AUTH_REQUIRED',
          message: '请先登录',
          data: null,
          requestId: 'expired',
        })
      }
      return success(config, { code: 'OK', message: 'success', data: {}, requestId: 'replayed' })
    }

    const client = createHttpClient({ adapter, readCookie: () => csrfToken })
    await client.patch('/reports/12', { title: 'Updated' })

    expect(seenTokens).toEqual(['old-token', 'new-token'])
  })

  it('replays a late stale 401 without starting a second refresh', async () => {
    let authenticated = false
    let refreshCalls = 0
    let notificationCalls = 0
    let releaseLateResponse: () => void = () => undefined
    const lateResponse = new Promise<void>((resolve) => {
      releaseLateResponse = () => resolve()
    })

    const adapter: AxiosAdapter = async (config) => {
      if (config.url === '/auth/refresh') {
        refreshCalls += 1
        authenticated = true
        return success(config, { code: 'OK', message: 'success', data: {}, requestId: 'refresh' })
      }
      if (config.url === '/notifications') {
        notificationCalls += 1
        if (notificationCalls === 1) {
          await lateResponse
          return failure(config, 401, {
            code: 'AUTH_REQUIRED',
            message: '请先登录',
            data: null,
            requestId: 'late-401',
          })
        }
      }
      if (!authenticated) {
        return failure(config, 401, {
          code: 'AUTH_REQUIRED',
          message: '请先登录',
          data: null,
          requestId: 'expired',
        })
      }
      return success(config, { code: 'OK', message: 'success', data: {}, requestId: 'ok' })
    }

    const client = createHttpClient({ adapter, readCookie: () => 'csrf-value' })
    const lateRequest = client.get('/notifications')
    await vi.waitFor(() => expect(notificationCalls).toBe(1))
    await client.get('/reports')
    releaseLateResponse()
    await lateRequest

    expect(refreshCalls).toBe(1)
    expect(notificationCalls).toBe(2)
  })

  it('does not refresh public auth requests or loop after a replayed 401', async () => {
    let refreshCalls = 0
    let protectedCalls = 0
    const adapter: AxiosAdapter = (config) => {
      if (config.url === '/auth/refresh') {
        refreshCalls += 1
        return success(config, { code: 'OK', message: 'success', data: {}, requestId: 'refresh' })
      }
      protectedCalls += 1
      return failure(config, 401, {
        code: 'AUTH_REQUIRED',
        message: '请先登录',
        data: null,
        requestId: 'unauthorized',
      })
    }
    const client = createHttpClient({ adapter, readCookie: () => 'csrf-value' })

    await expect(client.post('/auth/login', {}, { skipAuthRefresh: true })).rejects.toBeInstanceOf(ApiError)
    expect(refreshCalls).toBe(0)

    await expect(client.get('/reports')).rejects.toMatchObject({
      code: 'AUTH_REQUIRED',
      status: 401,
      requestId: 'unauthorized',
    })
    expect(refreshCalls).toBe(1)
    expect(protectedCalls).toBe(3)
  })

  it('keeps the original 401 when no CSRF cookie exists for refresh', async () => {
    let refreshCalls = 0
    const adapter: AxiosAdapter = (config) => {
      if (config.url === '/auth/refresh') refreshCalls += 1
      return failure(config, 401, {
        code: 'AUTH_REQUIRED',
        message: '请先登录',
        data: null,
        requestId: 'anonymous',
      })
    }
    const client = createHttpClient({ adapter, readCookie: () => undefined })

    await expect(client.get('/auth/session')).rejects.toMatchObject({
      code: 'AUTH_REQUIRED',
      requestId: 'anonymous',
    })
    expect(refreshCalls).toBe(0)
  })

  it('announces session expiry when refresh ultimately fails', async () => {
    const expired = vi.fn()
    window.addEventListener(SESSION_EXPIRED_EVENT, expired)
    const adapter: AxiosAdapter = (config) => failure(config, 401, {
      code: 'AUTH_REQUIRED',
      message: '请先登录',
      data: null,
      requestId: config.url === '/auth/refresh' ? 'refresh-expired' : 'request-expired',
    })
    const client = createHttpClient({ adapter, readCookie: () => 'csrf-value' })

    await expect(client.get('/reports')).rejects.toMatchObject({ code: 'AUTH_REQUIRED' })
    expect(expired).toHaveBeenCalledTimes(1)
    window.removeEventListener(SESSION_EXPIRED_EVENT, expired)
  })

  it('maps backend details and request IDs to ApiError', async () => {
    const adapter: AxiosAdapter = (config) => failure(config, 400, {
      code: 'VALIDATION_ERROR',
      message: '请求参数不正确',
      data: null,
      details: [{ field: 'title', reason: '标题不能为空' }],
      requestId: 'req-validation',
    })
    const client = createHttpClient({ adapter })

    const request = client.get('/reports', { skipAuthRefresh: true })
    await expect(request).rejects.toMatchObject({
      name: 'ApiError',
      code: 'VALIDATION_ERROR',
      status: 400,
      requestId: 'req-validation',
      details: [{ field: 'title', reason: '标题不能为空' }],
    })
  })
})
