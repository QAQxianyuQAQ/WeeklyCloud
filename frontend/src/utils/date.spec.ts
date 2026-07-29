import { describe, expect, it } from 'vitest'
import { isoWeekMonday, isoWeekNumber, weekLabel } from './date'

describe('ISO week helpers', () => {
  it('returns Monday for a mid-week date', () => {
    expect(isoWeekMonday(new Date(2026, 6, 29))).toBe('2026-07-27')
  })

  it('handles ISO week-year boundaries', () => {
    expect(isoWeekNumber('2027-01-01')).toEqual({ year: 2026, week: 53 })
    expect(weekLabel('2026-07-27')).toBe('2026 年第 31 周')
  })
})
