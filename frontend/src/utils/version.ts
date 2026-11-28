/** 比较两段形如 1.2.3 的版本号，返回 latest 是否比 current 新。 */
export function isNewer(latest: string, current: string): boolean {
  const a = latest.split('.').map((part) => Number.parseInt(part, 10) || 0)
  const b = current.split('.').map((part) => Number.parseInt(part, 10) || 0)
  const size = Math.max(a.length, b.length)
  for (let i = 0; i < size; i += 1) {
    const left = a[i] ?? 0
    const right = b[i] ?? 0
    if (left !== right) {
      return left > right
    }
  }
  return false
}
