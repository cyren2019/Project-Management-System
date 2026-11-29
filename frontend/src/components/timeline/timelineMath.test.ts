import { describe, expect, it } from 'vitest'
import { isoWeekNumber } from '@/utils/date'
import {
  ZOOM_PRESETS,
  buildMonthGroups,
  buildMonthTicks,
  buildTopGroups,
  buildWeekTicks,
  buildWindow,
  buildYearGroups,
  buildYearTicks,
  centerWindowOn,
  clampPxPerDay,
  clipBar,
  dateToX,
  gridStepFor,
  groupMilestonesByDate,
  maxStackCount,
  panWindow,
  parseZoomParam,
  pxFromSlider,
  sliderFromPx,
  totalDaysBetween,
  zoomWindow,
  unitFor,
  weekendOffset
} from './timelineMath'

describe('timelineMath', () => {
  it('converts dates to x without timezone drift', () => {
    expect(dateToX('2026-11-25', '2026-11-01', 96)).toBe(24 * 96)
    expect(dateToX('2026-11-01', '2026-11-01', 96)).toBe(0)
  })

  it('counts inclusive days', () => {
    expect(totalDaysBetween('2026-11-01', '2026-11-30')).toBe(30)
    expect(totalDaysBetween('2026-12-31', '2027-01-01')).toBe(2)
  })

  it('clips bars at both viewport edges', () => {
    const left = clipBar('2026-04-01', '2027-12-31', '2026-11-01', '2026-11-30', 30)
    expect(left.visible).toBe(true)
    expect(left.left).toBe(0)
    expect(left.width).toBe(30 * 30)
    expect(left.continuesLeft).toBe(true)
    expect(left.continuesRight).toBe(true)

    const inner = clipBar('2026-11-10', '2026-11-12', '2026-11-01', '2026-11-30', 30)
    expect(inner.left).toBe(9 * 30)
    expect(inner.width).toBe(3 * 30)
    expect(inner.continuesLeft).toBe(false)
    expect(inner.continuesRight).toBe(false)
  })

  it('hides bars outside the viewport', () => {
    const result = clipBar('2027-01-01', '2027-02-01', '2026-11-01', '2026-11-30', 30)
    expect(result.visible).toBe(false)
  })

  it('builds clipped month groups across a year boundary', () => {
    const groups = buildMonthGroups('2026-11-15', '2027-02-10', 10)
    expect(groups.map((g) => g.key)).toEqual(['2026-11', '2026-12', '2027-01', '2027-02'])
    expect(groups[0].width).toBe(16 * 10)
    expect(groups[1].width).toBe(31 * 10)
    expect(groups[3].width).toBe(10 * 10)
  })

  it('builds week ticks for wide views', () => {
    const ticks = buildWeekTicks('2026-11-01', '2026-11-30', 28)
    expect(ticks.length).toBeGreaterThan(3)
    expect(ticks[0].left).toBe(0)
    const covered = ticks.reduce((sum, tick) => sum + tick.width, 0)
    expect(covered).toBe(30 * 28)
  })

  it('labels week ticks with ISO week numbers', () => {
    const ticks = buildWeekTicks('2026-11-01', '2026-11-30', 28)
    expect(ticks[0].label).toBe('第44周')
    expect(ticks[1].label).toBe('第45周')
    expect(isoWeekNumber('2026-01-01')).toBe(1)
    expect(isoWeekNumber('2025-12-29')).toBe(1)
    expect(isoWeekNumber('2027-01-01')).toBe(53)
  })

  it('computes weekend gradient offset from the view start weekday', () => {
    expect(weekendOffset('2026-11-01', 10)).toBe(6 * 10)
    expect(weekendOffset('2026-11-07', 10)).toBe(0)
  })

  it('groups and stacks same-day milestones', () => {
    const groups = groupMilestonesByDate([
      { id: 1, date: '2026-11-25' },
      { id: 2, date: '2026-11-25' },
      { id: 3, date: '2026-11-26' }
    ])
    expect(groups['2026-11-25']).toHaveLength(2)
    expect(maxStackCount(groups)).toBe(2)
  })
})

describe('timelineMath scales', () => {
  it('keeps each preset inside its own tick unit', () => {
    for (const preset of ZOOM_PRESETS) {
      const span = 900 / preset.pxPerDay
      expect(unitFor(preset.pxPerDay, span)).toBe(preset.unit)
    }
  })

  it('builds a window that fills the viewport width', () => {
    const window = buildWindow('2026-11-29', 0, 36, 900)
    const days = totalDaysBetween(window.from, window.to)
    expect(days * window.px - window.offsetDays * window.px).toBeGreaterThanOrEqual(900)
    expect(days * window.px - window.offsetDays * window.px).toBeLessThan(900 + 36 * 3)
    expect(window.from).toBe('2026-11-29')
  })

  it('keeps the mouse anchor fixed while zooming', () => {
    const view = buildWindow('2026-11-29', 0, 36, 900)
    // 锚点 360px = 10 天，指针落在 2026-12-09
    const zoomed = zoomWindow(view, 72, 900, 360)
    expect(zoomed.from).toBe('2026-12-04')
    expect(zoomed.offsetDays).toBeCloseTo(0, 6)
    const withOffset = zoomWindow({
      px: 36, from: '2026-11-29', to: '2026-12-25', offsetDays: 0.5
    }, 72, 900, 360)
    expect(withOffset.from).toBe('2026-12-04')
    expect(withOffset.offsetDays).toBeCloseTo(0.5, 6)
  })

  it('pans by the dragged pixel distance', () => {
    const view = buildWindow('2026-11-29', 0, 36, 900)
    expect(panWindow(view, 72, 900).from).toBe('2026-11-27')
    expect(panWindow(view, -72, 900).from).toBe('2026-12-01')
  })

  it('centers a date fraction in the window', () => {
    const window = centerWindowOn('2026-11-29', 0.5, 36, 900)
    expect(window.from).toBe('2026-11-17')
    expect(window.offsetDays).toBeCloseTo(0, 6)
  })

  it('clamps zoom values and parses legacy URL params', () => {
    expect(clampPxPerDay(0.01)).toBe(0.6)
    expect(clampPxPerDay(99999)).toBe(240)
    expect(clampPxPerDay(Number.NaN)).toBe(36)
    expect(parseZoomParam('week')).toBe(13)
    expect(parseZoomParam('quarter')).toBe(36)
    expect(parseZoomParam('0.7')).toBe(0.7)
    expect(parseZoomParam('nonsense')).toBe(36)
  })

  it('maps the zoom slider logarithmically', () => {
    expect(pxFromSlider(0)).toBe(0.6)
    expect(pxFromSlider(100)).toBe(240)
    expect(pxFromSlider(50)).toBeGreaterThan(10)
    expect(pxFromSlider(50)).toBeLessThan(15)
    expect(sliderFromPx(36)).toBeGreaterThan(50)
    expect(sliderFromPx(pxFromSlider(30))).toBe(30)
  })

  it('switches tick units with the scale', () => {
    expect(unitFor(36, 36)).toBe('day')
    expect(unitFor(13, 100)).toBe('week')
    expect(unitFor(4, 300)).toBe('month')
    expect(unitFor(0.7, 1800)).toBe('year')
    expect(unitFor(1.5, 900)).toBe('year')
  })

  it('builds clipped month ticks', () => {
    const ticks = buildMonthTicks('2026-11-15', '2027-02-10', 10)
    expect(ticks.map((tick) => tick.key)).toEqual(['2026-11', '2026-12', '2027-01', '2027-02'])
    expect(ticks[0].left).toBe(0)
    expect(ticks[0].width).toBe(16 * 10)
    expect(ticks[3].width).toBe(10 * 10)
    const covered = ticks.reduce((sum, tick) => sum + tick.width, 0)
    expect(covered).toBe(totalDaysBetween('2026-11-15', '2027-02-10') * 10)
  })

  it('marks today on the matching tick only', () => {
    const years = buildYearTicks('2024-01-01', '2026-12-31', 0.6, '2026-11-29')
    expect(years.filter((tick) => tick.isToday).map((tick) => tick.key)).toEqual(['2026'])
    const months = buildMonthTicks('2026-01-01', '2026-12-31', 4, '2026-11-29')
    expect(months.filter((tick) => tick.isToday).map((tick) => tick.key)).toEqual(['2026-11'])
  })

  it('groups the top header by month or year', () => {
    expect(buildTopGroups('2026-11-15', '2027-02-10', 10, 'month').map((g) => g.key))
      .toEqual(['2026-11', '2026-12', '2027-01', '2027-02'])
    const years = buildYearGroups('2026-11-15', '2027-02-10', 10)
    expect(years.map((group) => group.key)).toEqual(['2026', '2027'])
    expect(years[0].width).toBe(47 * 10)
    expect(years[1].width).toBe(41 * 10)
  })

  it('builds year ticks and decade groups for the coarsest scale', () => {
    const ticks = buildYearTicks('2024-01-01', '2026-12-31', 0.6)
    expect(ticks.map((tick) => tick.label)).toEqual(['2024年', '2025年', '2026年'])
    const decades = buildTopGroups('2024-01-01', '2026-12-31', 0.6, 'decade')
    expect(decades.map((group) => group.label)).toEqual(['2020年代'])
  })

  it('only uses uniform grid steps for day and week scales', () => {
    expect(gridStepFor('day', 36)).toBe(36)
    expect(gridStepFor('week', 13)).toBe(91)
    expect(gridStepFor('month', 4)).toBeNull()
    expect(gridStepFor('year', 0.6)).toBeNull()
  })
})
