import {
  addDays,
  diffDays,
  isWeekend,
  parseDate,
  weekdayLabel
} from '@/utils/date'

export type ZoomLevel = 'month' | 'quarter'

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
      subLabel: '周',
      left: diffDays(clippedStart.format('YYYY-MM-DD'), viewStart) * dayWidth,
      width: days * dayWidth,
      isToday: !!today && !parseDate(today).isBefore(clippedStart, 'day')
        && !parseDate(today).isAfter(clippedEnd, 'day')
    })
    cursor = cursor.add(7, 'day')
  }
  return ticks
}

export function buildTicks(viewStart: string, viewEnd: string, zoom: ZoomLevel, dayWidth: number,
                           today?: string): Tick[] {
  return zoom === 'month'
    ? buildDayTicks(viewStart, viewEnd, dayWidth, today)
    : buildWeekTicks(viewStart, viewEnd, dayWidth, today)
}

export function weekendOffset(viewStart: string, dayWidth: number): number {
  const startDay = parseDate(viewStart).day()
  const daysUntilSaturday = (6 - startDay + 7) % 7
  return daysUntilSaturday * dayWidth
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
