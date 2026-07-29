import { describe, expect, it } from 'vitest'

import { createUuid } from './uuid'

describe('createUuid', () => {
  it('uses native randomUUID when the secure-context API is available', () => {
    const expected = '12345678-1234-4123-8123-123456789abc'
    const source = { randomUUID: () => expected } as unknown as Crypto

    expect(createUuid(source)).toBe(expected)
  })

  it('creates an RFC 4122 version 4 UUID when randomUUID is unavailable', () => {
    const source = {
      getRandomValues: (bytes: Uint8Array) => {
        bytes.fill(0xab)
        return bytes
      },
    } as unknown as Crypto

    expect(createUuid(source)).toBe('abababab-abab-4bab-abab-abababababab')
  })
})
