import { describe, expect, it } from 'vitest'
import {
  buildMonthGroups,
  buildWeekTicks,
  clipBar,
  dateToX,
  groupMilestonesByDate,
  maxStackCount,
  totalDaysBetween,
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
