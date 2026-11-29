import {
  addDays,
  diffDays,
  isoWeekNumber,
  isWeekend,
  parseDate,
  weekdayLabel
} from '@/utils/date'

/** 表头刻度单位：日 → 年。由缩放比例（每天像素宽）自动推导。 */
export type ScaleUnit = 'day' | 'week' | 'month' | 'year'

/** 表头上层的分组粒度。 */
export type GroupUnit = 'month' | 'year' | 'decade'

export const SCALE_ORDER: ScaleUnit[] = ['day', 'week', 'month', 'year']

export const SCALE_LABELS: Record<ScaleUnit, string> = {
  day: '日',
  week: '周',
  month: '月',
  year: '年'
}

/** 缩放范围：0.6px/天 ≈ 年刻度，240px/天为最细的日视图。 */
export const PX_PER_DAY_MIN = 0.6
export const PX_PER_DAY_MAX = 240
export const DEFAULT_PX_PER_DAY = 36

/** 单次视野的最大跨度（天），与后端时间轴上限一致。 */
export const MAX_SPAN_DAYS = 4000

/** 单个表头刻度数量上限，防止极端组合撑爆 DOM。 */
export const MAX_TICKS = 800

export interface ZoomPreset {
  unit: ScaleUnit
  label: string
  pxPerDay: number
}

/** 四档快捷缩放：像素宽均落在各自刻度单位的可读区间内。 */
export const ZOOM_PRESETS: ZoomPreset[] = [
  { unit: 'day', label: '日', pxPerDay: 36 },
  { unit: 'week', label: '周', pxPerDay: 13 },
  { unit: 'month', label: '月', pxPerDay: 4 },
  { unit: 'year', label: '年', pxPerDay: 0.7 }
]

const LEGACY_ZOOM: Record<string, number> = {
  day: 36,
  week: 13,
  month: 4,
  year: 0.7
}

const UNIT_DAYS: Record<ScaleUnit, number> = {
  day: 1,
  week: 7,
  month: 30.4375,
  year: 365.25
}

/** 刻度单元的最小可读像素宽。 */
const MIN_UNIT_WIDTH: Record<ScaleUnit, number> = {
  day: 24,
  week: 48,
  month: 48,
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

export interface ViewWindow {
  px: number
  from: string
  to: string
  /** 首日被隐藏的比例（0–1），用于亚日精度定位。 */
  offsetDays: number
}

const DAY_MS = 86_400_000

/** dayjs 对 day 单位的小数会取整，亚日偏移统一按毫秒加减。 */
function addDaysFraction(date: ReturnType<typeof parseDate>, days: number) {
  return date.add(days * DAY_MS, 'ms')
}

/** 窗口起点：日期 + 日内偏移。 */
function windowStart(view: Pick<ViewWindow, 'from' | 'offsetDays'>) {
  return addDaysFraction(parseDate(view.from), Math.min(1, Math.max(0, view.offsetDays)))
}

/**
 * 由起始时刻生成铺满 width 的窗口。末尾多留缓冲日，拖动/缩放越过日界时不必立刻等接口。
 * offsetDays 保留亚日精度，避免日期取整导致的缩放/拖动跳动。
 */
export function windowFromStart(start: ReturnType<typeof parseDate>, px: number, width: number): ViewWindow {
  const nextPx = clampPxPerDay(px)
  const date = start.format('YYYY-MM-DD')
  const offset = Math.min(0.9999, Math.max(0, start.diff(parseDate(date), 'day', true)))
  const span = width / nextPx
  const days = Math.max(2, Math.min(MAX_SPAN_DAYS, Math.ceil(offset + span) + 2))
  return { px: nextPx, from: date, to: addDays(date, days - 1), offsetDays: offset }
}

export function buildWindow(from: string, offsetDays: number, px: number, width: number): ViewWindow {
  return windowFromStart(
    addDaysFraction(parseDate(from), Math.min(1, Math.max(0, offsetDays))), px, width)
}

/** 缩放：保持 anchorX（图表内像素）处的日期时间不动，缩放中心即鼠标中心。 */
export function zoomWindow(view: ViewWindow, nextPx: number, width: number,
                           anchorX: number): ViewWindow {
  const start = windowStart(view)
  const x = Math.max(0, anchorX)
  const pointer = addDaysFraction(start, x / view.px)
  const next = clampPxPerDay(nextPx)
  return windowFromStart(addDaysFraction(pointer, -x / next), next, width)
}

/** 平移：窗口跟随鼠标横向拖动 dx 像素。 */
export function panWindow(view: ViewWindow, dxPx: number, width: number): ViewWindow {
  return windowFromStart(addDaysFraction(windowStart(view), -dxPx / view.px), view.px, width)
}

/** 让某天的 fraction（0–1，日中线=0.5）落在窗口正中。 */
export function centerWindowOn(date: string, fraction: number, px: number,
                               width: number): ViewWindow {
  const nextPx = clampPxPerDay(px)
  const center = addDaysFraction(parseDate(date), fraction)
  return windowFromStart(addDaysFraction(center, -(width / nextPx / 2)), nextPx, width)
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

/** 表头上层分组：日/周按月，月按年，年按十年。 */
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
  return scale === 'month' ? 'year' : 'month'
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
      label: `第${isoWeekNumber(weekStart.format('YYYY-MM-DD'))}周`,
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
    case 'day':
      return buildDayTicks(viewStart, viewEnd, dayWidth, today)
    case 'week':
      return buildWeekTicks(viewStart, viewEnd, dayWidth, today)
    case 'month':
      return buildMonthTicks(viewStart, viewEnd, dayWidth, today)
    default:
      return buildYearTicks(viewStart, viewEnd, dayWidth, today)
  }
}

/** 网格竖线间距：日/周为等距；月及以上由 tick 左边界逐条绘制。 */
export function gridStepFor(scale: ScaleUnit, dayWidth: number): number | null {
  switch (scale) {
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
