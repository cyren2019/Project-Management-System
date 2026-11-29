import {
  addDays,
  diffDays,
  isWeekend,
  parseDate,
  weekdayLabel
} from '@/utils/date'

/** 表头刻度单位：小时 → 年。由缩放比例（每天像素宽）自动推导。 */
export type ScaleUnit = 'hour' | 'day' | 'week' | 'month' | 'quarter' | 'year'

/** 表头上层的分组粒度。 */
export type GroupUnit = 'month' | 'year' | 'decade'

export const SCALE_ORDER: ScaleUnit[] = ['hour', 'day', 'week', 'month', 'quarter', 'year']

export const SCALE_LABELS: Record<ScaleUnit, string> = {
  hour: '时',
  day: '日',
  week: '周',
  month: '月',
  quarter: '季',
  year: '年'
}

/** 缩放范围：0.6px/天 ≈ 年刻度，1440px/天 = 60px/小时。 */
export const PX_PER_DAY_MIN = 0.6
export const PX_PER_DAY_MAX = 1440
export const DEFAULT_PX_PER_DAY = 36

/** 视野内容恒定宽度：缩放同时改变时间跨度，保证横向可滚动、锚点可居中。 */
export const CONTENT_WIDTH_PX = 2400

/** 单次视野的最大跨度（天），与后端时间轴上限一致。 */
export const MAX_SPAN_DAYS = 4000

/** 单个表头刻度数量上限，防止极端组合撑爆 DOM。 */
export const MAX_TICKS = 800

export interface ZoomPreset {
  unit: ScaleUnit
  label: string
  pxPerDay: number
}

/** 六档快捷缩放：像素宽均落在各自刻度单位的可读区间内。 */
export const ZOOM_PRESETS: ZoomPreset[] = [
  { unit: 'hour', label: '时', pxPerDay: 720 },
  { unit: 'day', label: '日', pxPerDay: 36 },
  { unit: 'week', label: '周', pxPerDay: 13 },
  { unit: 'month', label: '月', pxPerDay: 4 },
  { unit: 'quarter', label: '季', pxPerDay: 1.2 },
  { unit: 'year', label: '年', pxPerDay: 0.7 }
]

const LEGACY_ZOOM: Record<string, number> = {
  hour: 720,
  day: 36,
  week: 13,
  month: 4,
  quarter: 1.2,
  year: 0.7
}

const UNIT_DAYS: Record<ScaleUnit, number> = {
  hour: 1 / 24,
  day: 1,
  week: 7,
  month: 30.4375,
  quarter: 91.3125,
  year: 365.25
}

/** 刻度单元的最小可读像素宽。 */
const MIN_UNIT_WIDTH: Record<ScaleUnit, number> = {
  hour: 20,
  day: 24,
  week: 48,
  month: 48,
  quarter: 90,
  year: 48
}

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

export function clampPxPerDay(px: number): number {
  if (!Number.isFinite(px)) {
    return DEFAULT_PX_PER_DAY
  }
  return Math.min(PX_PER_DAY_MAX, Math.max(PX_PER_DAY_MIN, px))
}

/** 缩放对应的视野跨度：内容宽度恒定，缩放越细则跨度越小（最少 3 天，保证今日可居中）。 */
export function spanDaysForPx(pxPerDay: number): number {
  return Math.min(MAX_SPAN_DAYS, Math.max(3, Math.round(CONTENT_WIDTH_PX / clampPxPerDay(pxPerDay))))
}

/** 让指定跨度铺满内容宽度的缩放值。 */
export function fitPxPerDay(spanDays: number): number {
  return clampPxPerDay(CONTENT_WIDTH_PX / Math.max(3, spanDays))
}

/** 兼容旧 URL（zoom=week）与新的数值缩放。 */
export function parseZoomParam(raw: string, fallback = DEFAULT_PX_PER_DAY): number {
  if (!raw) {
    return fallback
  }
  const legacy = LEGACY_ZOOM[raw]
  if (legacy != null) {
    return legacy
  }
  const parsed = Number(raw)
  return Number.isFinite(parsed) && parsed > 0 ? clampPxPerDay(parsed) : fallback
}

/** 对数映射：滑块 0–100 ↔ 0.6–1440px/天。 */
export function pxFromSlider(value: number): number {
  const t = Math.min(100, Math.max(0, value)) / 100
  return Number((PX_PER_DAY_MIN * (PX_PER_DAY_MAX / PX_PER_DAY_MIN) ** t).toFixed(2))
}

export function sliderFromPx(pxPerDay: number): number {
  const clamped = clampPxPerDay(pxPerDay)
  const ratio = Math.log(clamped / PX_PER_DAY_MIN) / Math.log(PX_PER_DAY_MAX / PX_PER_DAY_MIN)
  return Math.round(ratio * 100)
}

/**
 * 自动刻度单位：取「列宽 ≥ 最小可读宽」且「列数 ≤ 上限」的最细单位。
 * 由缩放比例与视野跨度共同决定，确保小时到年的平滑切换。
 */
export function unitFor(pxPerDay: number, spanDays: number): ScaleUnit {
  const px = clampPxPerDay(pxPerDay)
  const span = Math.max(1, spanDays)
  for (const unit of SCALE_ORDER) {
    const width = UNIT_DAYS[unit] * px
    const count = span / UNIT_DAYS[unit]
    if (width >= MIN_UNIT_WIDTH[unit] && count <= MAX_TICKS) {
      return unit
    }
  }
  return 'year'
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

/** 年尺度下顶部分组按十年，避免与刻度行重复显示年份。 */
export function buildDecadeGroups(viewStart: string, viewEnd: string, dayWidth: number): MonthGroup[] {
  const groups: MonthGroup[] = []
  const start = parseDate(viewStart)
  const end = parseDate(viewEnd)
  let cursor = start.startOf('year').subtract(start.year() % 10, 'year')
  while (cursor.isBefore(end) || cursor.isSame(end, 'day')) {
    const decade = Math.floor(cursor.year() / 10) * 10
    const decadeEnd = cursor.add(9, 'year').endOf('year')
    const groupStart = cursor.isBefore(start) ? start : cursor
    const groupEnd = decadeEnd.isAfter(end) ? end : decadeEnd
    groups.push({
      key: `${decade}s`,
      label: `${decade}年代`,
      left: diffDays(groupStart.format('YYYY-MM-DD'), viewStart) * dayWidth,
      width: (diffDays(groupEnd.format('YYYY-MM-DD'), groupStart.format('YYYY-MM-DD')) + 1) * dayWidth
    })
    cursor = cursor.add(10, 'year')
  }
  return groups
}

/** 表头上层分组：时/日/周按月，月/季按年，年按十年。 */
export function buildTopGroups(viewStart: string, viewEnd: string, dayWidth: number,
                               unit: GroupUnit): MonthGroup[] {
  if (unit === 'decade') {
    return buildDecadeGroups(viewStart, viewEnd, dayWidth)
  }
  return unit === 'year'
    ? buildYearGroups(viewStart, viewEnd, dayWidth)
    : buildMonthGroups(viewStart, viewEnd, dayWidth)
}

export function topGroupUnit(scale: ScaleUnit): GroupUnit {
  if (scale === 'year') {
    return 'decade'
  }
  return scale === 'month' || scale === 'quarter' ? 'year' : 'month'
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

export function buildHourTicks(viewStart: string, viewEnd: string, dayWidth: number,
                               today?: string): Tick[] {
  const ticks: Tick[] = []
  const start = parseDate(viewStart).startOf('day')
  const end = parseDate(viewEnd).endOf('day')
  const width = dayWidth / 24
  let cursor = start
  let index = 0
  while (cursor.isBefore(end)) {
    const date = cursor.format('YYYY-MM-DD')
    const hour = cursor.hour()
    ticks.push({
      key: `${date}T${String(hour).padStart(2, '0')}`,
      label: String(hour).padStart(2, '0'),
      subLabel: hour === 0 ? `${cursor.month() + 1}/${cursor.date()}` : undefined,
      left: index * width,
      width,
      isToday: date === today
    })
    cursor = cursor.add(1, 'hour')
    index += 1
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

export function buildYearTicks(viewStart: string, viewEnd: string, dayWidth: number,
                               today?: string): Tick[] {
  const ticks: Tick[] = []
  const start = parseDate(viewStart)
  const end = parseDate(viewEnd)
  let cursor = start.startOf('year')
  while (cursor.isBefore(end) || cursor.isSame(end, 'day')) {
    const yearStart = cursor.isBefore(start) ? start : cursor
    const yearEnd = cursor.endOf('year').isAfter(end) ? end : cursor.endOf('year')
    ticks.push({
      key: cursor.format('YYYY'),
      label: `${cursor.year()}年`,
      left: diffDays(yearStart.format('YYYY-MM-DD'), viewStart) * dayWidth,
      width: (diffDays(yearEnd.format('YYYY-MM-DD'), yearStart.format('YYYY-MM-DD')) + 1) * dayWidth,
      isToday: !!today && !parseDate(today).isBefore(yearStart, 'day')
        && !parseDate(today).isAfter(yearEnd, 'day')
    })
    cursor = cursor.add(1, 'year')
  }
  return ticks
}

export function buildTicks(viewStart: string, viewEnd: string, scale: ScaleUnit, dayWidth: number,
                           today?: string): Tick[] {
  switch (scale) {
    case 'hour':
      return buildHourTicks(viewStart, viewEnd, dayWidth, today)
    case 'day':
      return buildDayTicks(viewStart, viewEnd, dayWidth, today)
    case 'week':
      return buildWeekTicks(viewStart, viewEnd, dayWidth, today)
    case 'month':
      return buildMonthTicks(viewStart, viewEnd, dayWidth, today)
    case 'quarter':
      return buildQuarterTicks(viewStart, viewEnd, dayWidth, today)
    default:
      return buildYearTicks(viewStart, viewEnd, dayWidth, today)
  }
}

/** 网格竖线间距：时/日/周为等距；月及以上由 tick 左边界逐条绘制。 */
export function gridStepFor(scale: ScaleUnit, dayWidth: number): number | null {
  switch (scale) {
    case 'hour':
      return dayWidth / 24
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
