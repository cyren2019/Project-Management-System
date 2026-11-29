import {
  addDays,
  diffDays,
  isWeekend,
  parseDate,
  weekdayLabel
} from '@/utils/date'

/** 时间尺度：日 / 周 / 月 / 季。每档只改变“每天像素宽”和刻度粒度，几何保持线性。 */
export type ZoomLevel = 'day' | 'week' | 'month' | 'quarter'

/** 表头下层的刻度粒度。 */
export type TickGranularity = 'day' | 'week' | 'month' | 'quarter'

/** 表头上层的分组粒度。 */
export type GroupUnit = 'month' | 'year'

export const DAY_WIDTH: Record<ZoomLevel, number> = {
  day: 36,
  week: 13,
  month: 4,
  quarter: 2
}

export const TICK_UNIT: Record<ZoomLevel, TickGranularity> = {
  day: 'day',
  week: 'week',
  month: 'month',
  quarter: 'quarter'
}

export const ZOOM_LABELS: Record<ZoomLevel, string> = {
  day: '日',
  week: '周',
  month: '月',
  quarter: '季'
}

export const ZOOM_ORDER: ZoomLevel[] = ['day', 'week', 'month', 'quarter']

export interface MonthGroup {
  key: string
  label: string
  left: number
  width: number
}

export interface Tick {
  key: string
  label: string
  subLabel?: string
  left: number
  width: number
  isWeekend?: boolean
  isToday?: boolean
}

export interface ClippedBar {
  visible: boolean
  left: number
  width: number
  continuesLeft: boolean
  continuesRight: boolean
}

export function dateToX(date: string, viewStart: string, dayWidth: number): number {
  return diffDays(date, viewStart) * dayWidth
}

export function totalDaysBetween(from: string, to: string): number {
  return diffDays(to, from) + 1
}

export function clipBar(start: string, end: string, viewStart: string, viewEnd: string,
                        dayWidth: number): ClippedBar {
  const totalDays = totalDaysBetween(viewStart, viewEnd)
  const startDay = diffDays(start, viewStart)
  const endDay = diffDays(end, viewStart)
  const clippedStart = Math.max(0, startDay)
  const clippedEnd = Math.min(totalDays - 1, endDay)
  if (clippedEnd < clippedStart || endDay < 0 || startDay > totalDays - 1) {
    return { visible: false, left: 0, width: 0, continuesLeft: false, continuesRight: false }
  }
  return {
    visible: true,
    left: clippedStart * dayWidth,
    width: (clippedEnd - clippedStart + 1) * dayWidth,
    continuesLeft: startDay < 0,
    continuesRight: endDay > totalDays - 1
  }
}

export function buildMonthGroups(viewStart: string, viewEnd: string, dayWidth: number): MonthGroup[] {
  const groups: MonthGroup[] = []
  const start = parseDate(viewStart)
  const end = parseDate(viewEnd)
  let cursor = start.startOf('month')
  while (cursor.isBefore(end) || cursor.isSame(end, 'day')) {
    const monthStart = cursor.isBefore(start) ? start : cursor
    const monthEnd = cursor.endOf('month').isAfter(end) ? end : cursor.endOf('month')
    groups.push({
      key: cursor.format('YYYY-MM'),
      label: `${cursor.year()}年${cursor.month() + 1}月`,
      left: diffDays(monthStart.format('YYYY-MM-DD'), viewStart) * dayWidth,
      width: (diffDays(monthEnd.format('YYYY-MM-DD'), monthStart.format('YYYY-MM-DD')) + 1) * dayWidth
    })
    cursor = cursor.add(1, 'month')
  }
  return groups
}

export function buildYearGroups(viewStart: string, viewEnd: string, dayWidth: number): MonthGroup[] {
  const groups: MonthGroup[] = []
  const start = parseDate(viewStart)
  const end = parseDate(viewEnd)
  let cursor = start.startOf('year')
  while (cursor.isBefore(end) || cursor.isSame(end, 'day')) {
    const yearStart = cursor.isBefore(start) ? start : cursor
    const yearEnd = cursor.endOf('year').isAfter(end) ? end : cursor.endOf('year')
    groups.push({
      key: cursor.format('YYYY'),
      label: `${cursor.year()}年`,
      left: diffDays(yearStart.format('YYYY-MM-DD'), viewStart) * dayWidth,
      width: (diffDays(yearEnd.format('YYYY-MM-DD'), yearStart.format('YYYY-MM-DD')) + 1) * dayWidth
    })
    cursor = cursor.add(1, 'year')
  }
  return groups
}

/** 表头上层分组：日/周尺度按月，月/季尺度按年。 */
export function buildTopGroups(viewStart: string, viewEnd: string, dayWidth: number,
                               unit: GroupUnit): MonthGroup[] {
  return unit === 'year'
    ? buildYearGroups(viewStart, viewEnd, dayWidth)
    : buildMonthGroups(viewStart, viewEnd, dayWidth)
}

export function buildDayTicks(viewStart: string, viewEnd: string, dayWidth: number,
                              today?: string): Tick[] {
  const ticks: Tick[] = []
  const total = totalDaysBetween(viewStart, viewEnd)
  for (let i = 0; i < total; i += 1) {
    const date = addDays(viewStart, i)
    ticks.push({
      key: date,
      label: String(parseDate(date).date()),
      subLabel: weekdayLabel(date),
      left: i * dayWidth,
      width: dayWidth,
      isWeekend: isWeekend(date),
      isToday: date === today
    })
  }
  return ticks
}

export function buildWeekTicks(viewStart: string, viewEnd: string, dayWidth: number,
                               today?: string): Tick[] {
  const ticks: Tick[] = []
  const end = parseDate(viewEnd)
  let cursor = parseDate(viewStart)
  const offsetToMonday = (cursor.day() + 6) % 7
  cursor = cursor.subtract(offsetToMonday, 'day')
  while (cursor.isBefore(end) || cursor.isSame(end, 'day')) {
    const weekStart = cursor
    const weekEnd = cursor.add(6, 'day')
    const clippedStart = weekStart.isBefore(parseDate(viewStart)) ? parseDate(viewStart) : weekStart
    const clippedEnd = weekEnd.isAfter(end) ? end : weekEnd
    const days = diffDays(clippedEnd.format('YYYY-MM-DD'), clippedStart.format('YYYY-MM-DD')) + 1
    ticks.push({
      key: weekStart.format('YYYY-MM-DD'),
      label: `${weekStart.month() + 1}/${weekStart.date()}`,
      left: diffDays(clippedStart.format('YYYY-MM-DD'), viewStart) * dayWidth,
      width: days * dayWidth,
      isToday: !!today && !parseDate(today).isBefore(clippedStart, 'day')
        && !parseDate(today).isAfter(clippedEnd, 'day')
    })
    cursor = cursor.add(7, 'day')
  }
  return ticks
}

export function buildMonthTicks(viewStart: string, viewEnd: string, dayWidth: number,
                                today?: string): Tick[] {
  const ticks: Tick[] = []
  const start = parseDate(viewStart)
  const end = parseDate(viewEnd)
  let cursor = start.startOf('month')
  while (cursor.isBefore(end) || cursor.isSame(end, 'day')) {
    const monthStart = cursor.isBefore(start) ? start : cursor
    const monthEnd = cursor.endOf('month').isAfter(end) ? end : cursor.endOf('month')
    ticks.push({
      key: cursor.format('YYYY-MM'),
      label: `${cursor.month() + 1}月`,
      left: diffDays(monthStart.format('YYYY-MM-DD'), viewStart) * dayWidth,
      width: (diffDays(monthEnd.format('YYYY-MM-DD'), monthStart.format('YYYY-MM-DD')) + 1) * dayWidth,
      isToday: !!today && !parseDate(today).isBefore(monthStart, 'day')
        && !parseDate(today).isAfter(monthEnd, 'day')
    })
    cursor = cursor.add(1, 'month')
  }
  return ticks
}

export function buildQuarterTicks(viewStart: string, viewEnd: string, dayWidth: number,
                                  today?: string): Tick[] {
  const ticks: Tick[] = []
  const start = parseDate(viewStart)
  const end = parseDate(viewEnd)
  let cursor = start.startOf('month').subtract(start.month() % 3, 'month')
  while (cursor.isBefore(end) || cursor.isSame(end, 'day')) {
    const quarter = Math.floor(cursor.month() / 3) + 1
    const quarterStart = cursor.isBefore(start) ? start : cursor
    const quarterEnd = cursor.add(2, 'month').endOf('month').isAfter(end)
      ? end
      : cursor.add(2, 'month').endOf('month')
    ticks.push({
      key: `${cursor.year()}-Q${quarter}`,
      label: `Q${quarter}`,
      subLabel: `${cursor.year()}`,
      left: diffDays(quarterStart.format('YYYY-MM-DD'), viewStart) * dayWidth,
      width: (diffDays(quarterEnd.format('YYYY-MM-DD'), quarterStart.format('YYYY-MM-DD')) + 1) * dayWidth,
      isToday: !!today && !parseDate(today).isBefore(quarterStart, 'day')
        && !parseDate(today).isAfter(quarterEnd, 'day')
    })
    cursor = cursor.add(3, 'month')
  }
  return ticks
}

export function buildTicks(viewStart: string, viewEnd: string, zoom: ZoomLevel, dayWidth: number,
                           today?: string): Tick[] {
  switch (TICK_UNIT[zoom]) {
    case 'day':
      return buildDayTicks(viewStart, viewEnd, dayWidth, today)
    case 'week':
      return buildWeekTicks(viewStart, viewEnd, dayWidth, today)
    case 'month':
      return buildMonthTicks(viewStart, viewEnd, dayWidth, today)
    default:
      return buildQuarterTicks(viewStart, viewEnd, dayWidth, today)
  }
}

/** 网格竖线的间距：日尺度按天，周尺度按周，月/季尺度按月（非均匀，由组件逐条绘制）。 */
export function gridStepFor(zoom: ZoomLevel, dayWidth: number): number | null {
  switch (TICK_UNIT[zoom]) {
    case 'day':
      return dayWidth
    case 'week':
      return dayWidth * 7
    default:
      return null
  }
}

export function weekendOffset(viewStart: string, dayWidth: number): number {
  const startDay = parseDate(viewStart).day()
  const daysUntilSaturday = (6 - startDay + 7) % 7
  return daysUntilSaturday * dayWidth
}

/** 根据项目跨度挑选最合适的尺度，使内容宽度落在可读范围。 */
export function zoomForSpan(days: number): ZoomLevel {
  if (days <= 38) {
    return 'day'
  }
  if (days <= 107) {
    return 'week'
  }
  if (days <= 350) {
    return 'month'
  }
  return 'quarter'
}

export function groupMilestonesByDate<T extends { date: string }>(items: T[]): Record<string, T[]> {
  const grouped: Record<string, T[]> = {}
  for (const item of items) {
    if (!grouped[item.date]) {
      grouped[item.date] = []
    }
    grouped[item.date].push(item)
  }
  for (const key of Object.keys(grouped)) {
    grouped[key].sort((a, b) => a.date.localeCompare(b.date))
  }
  return grouped
}

export function maxStackCount(groups: Record<string, unknown[]>): number {
  return Object.values(groups).reduce((max, list) => Math.max(max, list.length), 0)
}

export function monthWidthPx(viewStart: string, viewEnd: string, dayWidth: number): number {
  return totalDaysBetween(viewStart, viewEnd) * dayWidth
}
