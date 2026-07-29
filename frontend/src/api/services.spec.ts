import {
  AxiosHeaders,
  type AxiosAdapter,
  type AxiosProgressEvent,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { http } from './client'
import {
  adminListUsers,
  adminUpdateUser,
  createComment,
  getMediaContentUrl,
  getSystemSettings,
  listReports,
  uploadReportImage,
  updateSystemSettings,
} from './services'

function success(
  config: InternalAxiosRequestConfig,
  data: unknown,
): Promise<AxiosResponse> {
  return Promise.resolve({
    config,
    data: { code: 'OK', message: 'success', data, requestId: 'request-id' },
    headers: new AxiosHeaders(),
    status: 200,
    statusText: 'OK',
  })
}

describe('API services', () => {
  const originalAdapter = http.defaults.adapter
  let requests: InternalAxiosRequestConfig[]
  let responsePayload: unknown

  beforeEach(() => {
    requests = []
    responsePayload = null
    const adapter: AxiosAdapter = (config) => {
      requests.push(config)
      return success(config, responsePayload)
    }
    http.defaults.adapter = adapter
  })

  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('unwraps list data and sends report filters as query parameters', async () => {
    responsePayload = {
      items: [],
      page: { hasMore: false, nextCursor: null },
    }

    const result = await listReports({
      departmentId: '12',
      weekYear: 2026,
      weekNo: 31,
      scope: 'MY_FAVORITES',
      sort: 'HOT',
      featuredOnly: true,
      cursor: 'next-page',
      limit: 20,
    })

    expect(result).toEqual(responsePayload)
    expect(requests[0]?.method).toBe('get')
    expect(requests[0]?.url).toBe('/reports')
    expect(requests[0]?.params).toMatchObject({
      departmentId: '12',
      weekNo: 31,
      scope: 'MY_FAVORITES',
      sort: 'HOT',
      limit: 20,
    })
  })

  it('sends comment idempotency keys without changing string IDs', async () => {
    responsePayload = { id: '987' }

    const result = await createComment(
      '123',
      { content: '已处理', mentionedUserIds: ['456'] },
      { idempotencyKey: '01234567-89ab-4cde-8fab-0123456789ab' },
    )

    const request = requests[0]
    expect(result).toEqual({ id: '987' })
    expect(request?.url).toBe('/reports/123/comments')
    expect(AxiosHeaders.from(request?.headers).get('Idempotency-Key'))
      .toBe('01234567-89ab-4cde-8fab-0123456789ab')
    expect(JSON.parse(String(request?.data))).toEqual({
      content: '已处理',
      mentionedUserIds: ['456'],
    })
  })

  it('builds authenticated media URLs and uploads multipart files', async () => {
    const media = {
      id: '88',
      url: '/api/v1/media/88/content',
      mimeType: 'image/png',
      sizeBytes: 4,
      width: 1,
      height: 1,
    }
    responsePayload = media
    const file = new File(['data'], 'report.png', { type: 'image/png' })
    const onProgress = vi.fn()

    const result = await uploadReportImage(file, {
      idempotencyKey: '12345678-89ab-4cde-8fab-0123456789ab',
      onProgress,
    })

    expect(result).toEqual(media)
    expect(requests[0]?.url).toBe('/media/images')
    expect(requests[0]?.data).toBeInstanceOf(FormData)
    const uploadedFile = (requests[0]?.data as FormData).get('file')
    expect(uploadedFile).toBeInstanceOf(File)
    expect((uploadedFile as File).name).toBe('report.png')
    requests[0]?.onUploadProgress?.({ loaded: 3, total: 4 } as AxiosProgressEvent)
    expect(onProgress).toHaveBeenCalledWith(75)
    expect(getMediaContentUrl('88')).toBe('/api/v1/media/88/content')
  })

  it('uses the documented admin member endpoints with string IDs', async () => {
    responsePayload = { items: [], page: { hasMore: false, nextCursor: null } }
    await adminListUsers({ departmentId: '2', role: 'LEADER', status: 'ACTIVE', q: '苏' })
    expect(requests[0]?.url).toBe('/admin/users')
    expect(requests[0]?.params).toMatchObject({ departmentId: '2', role: 'LEADER', status: 'ACTIVE', q: '苏' })

    responsePayload = { id: '18', role: 'LEADER' }
    await adminUpdateUser('18', { departmentId: '3', role: 'LEADER', status: 'ACTIVE' })
    expect(requests[1]?.method).toBe('patch')
    expect(requests[1]?.url).toBe('/admin/users/18')
    expect(JSON.parse(String(requests[1]?.data))).toEqual({ departmentId: '3', role: 'LEADER', status: 'ACTIVE' })
  })

  it('reads and updates documented system settings', async () => {
    responsePayload = { anonymousCommentsEnabled: false, reportReminderEnabled: true, reportReminderTime: 'SUN 20:00' }
    await getSystemSettings()
    expect(requests[0]?.method).toBe('get')
    expect(requests[0]?.url).toBe('/admin/settings')

    await updateSystemSettings({ anonymousCommentsEnabled: true, reportReminderTime: 'FRI 18:30' })
    expect(requests[1]?.method).toBe('patch')
    expect(requests[1]?.url).toBe('/admin/settings')
    expect(JSON.parse(String(requests[1]?.data))).toEqual({ anonymousCommentsEnabled: true, reportReminderTime: 'FRI 18:30' })
  })
})
