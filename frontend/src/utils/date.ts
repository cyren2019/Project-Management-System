import dayjs, { type Dayjs } from 'dayjs'
import customParseFormat from 'dayjs/plugin/customParseFormat'

dayjs.extend(customParseFormat)

export const DATE_FORMAT = 'YYYY-MM-DD'

/**
 * Business dates are plain calendar dates. Parsing with a format (instead of
 * `new Date('YYYY-MM-DD')`) avoids UTC conversion shifting the day.
 */
export function parseDate(value: string): Dayjs {
  return dayjs(value, DATE_FORMAT)
}

export function formatDate(value?: string | null): string {
  return value ? parseDate(value).format(DATE_FORMAT) : ''
}

export function todayString(): string {
  return dayjs().format(DATE_FORMAT)
}

export function addDays(value: string, days: number): string {
  return parseDate(value).add(days, 'day').format(DATE_FORMAT)
}

export function diffDays(a: string, b: string): number {
  return parseDate(a).diff(parseDate(b), 'day')
}

export function startOfMonth(value?: string): string {
  return (value ? parseDate(value) : dayjs()).startOf('month').format(DATE_FORMAT)
}

export function endOfMonth(value?: string): string {
  return (value ? parseDate(value) : dayjs()).endOf('month').format(DATE_FORMAT)
}

export function addMonths(value: string, months: number): string {
  return parseDate(value).add(months, 'month').format(DATE_FORMAT)
}

export function isWeekend(value: string): boolean {
  const day = parseDate(value).day()
  return day === 0 || day === 6
}

export function weekdayLabel(value: string): string {
  return ['日', '一', '二', '三', '四', '五', '六'][parseDate(value).day()]
}

export function clampDate(value: string, min: string, max: string): string {
  if (parseDate(value).isBefore(parseDate(min))) {
    return min
  }
  if (parseDate(value).isAfter(parseDate(max))) {
    return max
  }
  return value
}

export function centerDateOf(from: string, to: string): string {
  const days = diffDays(to, from)
  return addDays(from, Math.floor(days / 2))
}

export function humanDate(value?: string | null): string {
  return value ? parseDate(value).format('YYYY-MM-DD') : '-'
}
