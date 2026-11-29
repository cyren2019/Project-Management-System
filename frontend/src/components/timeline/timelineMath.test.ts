import { describe, expect, it } from 'vitest'
import {
  DAY_WIDTH,
  buildMonthGroups,
  buildMonthTicks,
  buildQuarterTicks,
  buildTopGroups,
  buildWeekTicks,
  buildYearGroups,
  clipBar,
  dateToX,
  gridStepFor,
  groupMilestonesByDate,
  maxStackCount,
  totalDaysBetween,
  weekendOffset,
  zoomForSpan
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
  it('uses readable per-day widths for each zoom', () => {
    expect(DAY_WIDTH.day).toBeGreaterThan(DAY_WIDTH.week)
    expect(DAY_WIDTH.week).toBeGreaterThan(DAY_WIDTH.month)
    expect(DAY_WIDTH.month).toBeGreaterThan(DAY_WIDTH.quarter)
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

  it('picks a zoom level from the project span', () => {
    expect(zoomForSpan(10)).toBe('day')
    expect(zoomForSpan(38)).toBe('day')
    expect(zoomForSpan(39)).toBe('week')
    expect(zoomForSpan(107)).toBe('week')
    expect(zoomForSpan(108)).toBe('month')
    expect(zoomForSpan(350)).toBe('month')
    expect(zoomForSpan(351)).toBe('quarter')
  })

  it('only uses uniform grid steps for day and week scales', () => {
    expect(gridStepFor('day', 36)).toBe(36)
    expect(gridStepFor('week', 13)).toBe(91)
    expect(gridStepFor('month', 4)).toBeNull()
    expect(gridStepFor('quarter', 2)).toBeNull()
  })
})
