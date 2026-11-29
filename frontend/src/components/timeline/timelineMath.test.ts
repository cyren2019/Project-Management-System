import { describe, expect, it } from 'vitest'
import {
  ZOOM_PRESETS,
  buildHourTicks,
  buildMonthGroups,
  buildMonthTicks,
  buildQuarterTicks,
  buildTopGroups,
  buildWeekTicks,
  buildYearGroups,
  buildYearTicks,
  clampPxPerDay,
  clipBar,
  dateToX,
  fitPxPerDay,
  gridStepFor,
  groupMilestonesByDate,
  maxStackCount,
  parseZoomParam,
  pxFromSlider,
  sliderFromPx,
  spanDaysForPx,
  totalDaysBetween,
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

  it('builds week ticks for quarter view', () => {
    const ticks = buildWeekTicks('2026-11-01', '2026-11-30', 28)
    expect(ticks.length).toBeGreaterThan(3)
    expect(ticks[0].left).toBe(0)
    const covered = ticks.reduce((sum, tick) => sum + tick.width, 0)
    expect(covered).toBe(30 * 28)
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
      const span = spanDaysForPx(preset.pxPerDay)
      expect(unitFor(preset.pxPerDay, span)).toBe(preset.unit)
    }
  })

  it('derives the view span from the zoom ratio', () => {
    expect(spanDaysForPx(36)).toBe(67)
    expect(spanDaysForPx(13)).toBe(185)
    expect(spanDaysForPx(0.6)).toBe(4000)
    expect(spanDaysForPx(1440)).toBe(3)
    expect(fitPxPerDay(spanDaysForPx(36))).toBeCloseTo(36, 0)
  })

  it('clamps zoom values and parses legacy URL params', () => {
    expect(clampPxPerDay(0.01)).toBe(0.6)
    expect(clampPxPerDay(99999)).toBe(1440)
    expect(clampPxPerDay(Number.NaN)).toBe(36)
    expect(parseZoomParam('week')).toBe(13)
    expect(parseZoomParam('quarter')).toBe(1.2)
    expect(parseZoomParam('0.7')).toBe(0.7)
    expect(parseZoomParam('nonsense')).toBe(36)
  })

  it('maps the zoom slider logarithmically', () => {
    expect(pxFromSlider(0)).toBe(0.6)
    expect(pxFromSlider(100)).toBe(1440)
    expect(pxFromSlider(50)).toBeGreaterThan(20)
    expect(pxFromSlider(50)).toBeLessThan(60)
    expect(sliderFromPx(36)).toBeGreaterThan(50)
    expect(sliderFromPx(pxFromSlider(30))).toBe(30)
  })

  it('switches tick units with the scale', () => {
    expect(unitFor(720, 3)).toBe('hour')
    expect(unitFor(36, 67)).toBe('day')
    expect(unitFor(13, 185)).toBe('week')
    expect(unitFor(4, 600)).toBe('month')
    expect(unitFor(1.2, 2000)).toBe('quarter')
    expect(unitFor(0.7, 3429)).toBe('year')
    expect(unitFor(1, 2400)).toBe('quarter')
  })

  it('builds hour ticks for the finest scale', () => {
    const ticks = buildHourTicks('2026-11-01', '2026-11-02', 720)
    expect(ticks).toHaveLength(48)
    expect(ticks[0].key).toBe('2026-11-01T00')
    expect(ticks[0].width).toBe(30)
    expect(ticks[24].subLabel).toBe('11/2')
    expect(ticks.reduce((sum, tick) => sum + tick.width, 0)).toBe(1440)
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

  it('builds quarter ticks aligned to calendar quarters', () => {
    const ticks = buildQuarterTicks('2026-11-15', '2027-05-10', 10)
    expect(ticks.map((tick) => tick.key)).toEqual(['2026-Q4', '2027-Q1', '2027-Q2'])
    expect(ticks[0].label).toBe('Q4')
    expect(ticks[0].width).toBe(47 * 10)
    expect(ticks[1].width).toBe(90 * 10)
    expect(ticks[2].width).toBe(40 * 10)
  })

  it('marks today on the matching tick only', () => {
    const ticks = buildQuarterTicks('2026-01-01', '2026-12-31', 2, '2026-11-29')
    expect(ticks.filter((tick) => tick.isToday).map((tick) => tick.key)).toEqual(['2026-Q4'])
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

  it('only uses uniform grid steps for hour, day and week scales', () => {
    expect(gridStepFor('hour', 720)).toBe(30)
    expect(gridStepFor('day', 36)).toBe(36)
    expect(gridStepFor('week', 13)).toBe(91)
    expect(gridStepFor('month', 4)).toBeNull()
    expect(gridStepFor('quarter', 2)).toBeNull()
    expect(gridStepFor('year', 0.6)).toBeNull()
  })
})
