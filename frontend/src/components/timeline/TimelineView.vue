<template>
  <div class="timeline">
    <div class="tl-toolbar">
      <el-date-picker
        v-model="range"
        type="daterange"
        size="small"
        value-format="YYYY-MM-DD"
        range-separator="至"
        start-placeholder="视野开始"
        end-placeholder="视野结束"
        class="range-picker"
      />
      <el-button size="small" @click="applyRange">应用</el-button>

      <el-button-group class="zoom-group">
        <el-button
          size="small"
          :type="zoom === 'month' ? 'primary' : 'info'"
          @click="$emit('zoom', 'month')"
        >
          月
        </el-button>
        <el-button
          size="small"
          :type="zoom === 'quarter' ? 'primary' : 'info'"
          @click="$emit('zoom', 'quarter')"
        >
          季
        </el-button>
      </el-button-group>

      <el-button size="small" @click="$emit('reset-view')">重置视野</el-button>
      <el-button size="small" @click="scrollToToday">今天</el-button>

      <span class="toolbar-meta">
        共 {{ rows.length }} 个项目 · {{ totalMilestones }} 个节点
      </span>
    </div>

    <div ref="scrollEl" class="timeline-scroll" v-loading="loading">
      <div class="timeline-body" :style="{ width: `${PROJECT_COL_WIDTH + timelineWidth}px` }">
        <div class="tl-header">
          <div class="corner">项目</div>
          <div class="head-track" :style="{ width: `${timelineWidth}px` }">
            <div class="month-row">
              <div
                v-for="month in monthGroups"
                :key="month.key"
                class="month-cell"
                :style="{ left: `${month.left}px`, width: `${month.width}px` }"
              >
                {{ month.label }}
              </div>
            </div>
            <div class="tick-row">
              <div
                v-for="tick in ticks"
                :key="tick.key"
                class="tick"
                :class="{ weekend: tick.isWeekend, today: tick.isToday }"
                :style="{ left: `${tick.left}px`, width: `${tick.width}px` }"
              >
                <span class="tick-label">{{ tick.label }}</span>
                <span v-if="tick.subLabel" class="tick-sub">{{ tick.subLabel }}</span>
              </div>
            </div>
          </div>
        </div>

        <div v-if="!rows.length" class="tl-empty">
          <el-empty description="当前视野内没有项目，试试调整筛选或时间范围" />
        </div>

        <div
          v-for="layout in layouts"
          :key="layout.row.project.id"
          class="tl-row"
          :style="{ height: `${layout.height}px` }"
          @click="$emit('select-project', layout.row.project.id)"
        >
          <div
            class="project-cell"
            :class="{ selected: layout.row.project.id === selectedProjectId }"
          >
            <div class="pc-name" :title="layout.row.project.name">
              {{ layout.row.project.name }}
            </div>
            <div class="pc-meta">
              <span
                class="pc-dot"
                :style="{ background: layout.row.project.type.color || 'var(--pms-muted)' }"
              />
              <span class="pc-type">{{ layout.row.project.type.label }}</span>
              <el-tag size="small" :type="PROJECT_STATUS_TAG[layout.row.project.status]">
                {{ PROJECT_STATUS_LABELS[layout.row.project.status] }}
              </el-tag>
            </div>
            <div class="pc-dates" :class="{ overdue: layout.row.project.overdue }">
              {{ layout.row.project.startDate }} ~ {{ layout.row.project.plannedEndDate }}
            </div>
            <div class="pc-progress">
              <el-progress
                :percentage="layout.row.project.progress ?? 0"
                :stroke-width="4"
                :show-text="false"
              />
              <span>{{ layout.row.project.progress ?? 0 }}%</span>
            </div>
          </div>

          <div class="track" :style="trackStyle">
            <div
              v-if="layout.bar.visible"
              class="project-bar"
              :class="{ 'continues-left': layout.bar.continuesLeft, 'continues-right': layout.bar.continuesRight }"
              :style="{
                left: `${layout.bar.left}px`,
                width: `${layout.bar.width}px`,
                background: layout.row.project.type.color || 'var(--pms-primary)'
              }"
              :title="`${layout.row.project.name} · ${layout.row.project.startDate} ~ ${layout.row.project.plannedEndDate}`"
            />
            <div
              v-if="layout.tail && layout.tail.visible"
              class="overdue-tail"
              :style="{ left: `${layout.tail.left}px`, width: `${layout.tail.width}px` }"
            />

            <div
              v-for="chip in layout.chips"
              :key="chip.id"
              class="ms-chip"
              :class="{
                done: chip.done,
                overdue: chip.overdue,
                selected: chip.id === selectedMilestoneId,
                compact: zoom === 'quarter'
              }"
              :style="{
                left: `${chip.left}px`,
                top: `${chip.top}px`,
                width: `${chip.width}px`,
                background: chip.color
              }"
              :title="chip.title"
              @click.stop="$emit('select-milestone', chip.id)"
            >
              <span class="chip-text">{{ chip.done ? '✓ ' : '' }}{{ chip.name }}</span>
            </div>

            <div
              v-if="todayInView"
              class="today-line"
              :style="{ left: `${todayX + dayWidth / 2}px` }"
            />
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import type { TimelineRow } from '@/types'
import {
  buildMonthGroups,
  buildTicks,
  clipBar,
  dateToX,
  groupMilestonesByDate,
  weekendOffset,
  type ClippedBar,
  type ZoomLevel
} from './timelineMath'
import { parseDate, todayString } from '@/utils/date'
import {
  MILESTONE_STATUS_LABELS,
  PROJECT_STATUS_LABELS,
  PROJECT_STATUS_TAG
} from '@/constants'

const PROJECT_COL_WIDTH = 250

const props = defineProps<{
  rows: TimelineRow[]
  viewFrom: string
  viewTo: string
  zoom: ZoomLevel
  selectedProjectId: number | null
  selectedMilestoneId: number | null
  loading: boolean
}>()

const emit = defineEmits<{
  (e: 'select-project', id: number): void
  (e: 'select-milestone', id: number): void
  (e: 'update-range', range: { from: string; to: string }): void
  (e: 'reset-view'): void
  (e: 'zoom', level: ZoomLevel): void
}>()

const scrollEl = ref<HTMLElement | null>(null)
const today = todayString()
const dayWidth = computed(() => (props.zoom === 'month' ? 96 : 28))
const range = ref<string[] | null>([props.viewFrom, props.viewTo])

watch(() => [props.viewFrom, props.viewTo], () => {
  range.value = [props.viewFrom, props.viewTo]
})

const timelineWidth = computed(() => {
  const days = parseDate(props.viewTo).diff(parseDate(props.viewFrom), 'day') + 1
  return Math.max(days, 1) * dayWidth.value
})

const monthGroups = computed(() =>
  buildMonthGroups(props.viewFrom, props.viewTo, dayWidth.value))

const ticks = computed(() =>
  buildTicks(props.viewFrom, props.viewTo, props.zoom, dayWidth.value, today))

const totalMilestones = computed(() =>
  props.rows.reduce((sum, row) => sum + row.milestones.length, 0))

const todayInView = computed(() =>
  !parseDate(today).isBefore(parseDate(props.viewFrom))
  && !parseDate(today).isAfter(parseDate(props.viewTo)))

const todayX = computed(() => dateToX(today, props.viewFrom, dayWidth.value))

const weekendOffsetPx = computed(() => weekendOffset(props.viewFrom, dayWidth.value))

const gridStep = computed(() =>
  props.zoom === 'month' ? dayWidth.value : dayWidth.value * 7)

const trackStyle = computed(() => ({
  width: `${timelineWidth.value}px`,
  '--grid-step': `${gridStep.value}px`,
  backgroundImage: `linear-gradient(to right, rgba(241, 245, 249, 0.95) 0, rgba(241, 245, 249, 0.95) ${dayWidth.value * 2}px, transparent ${dayWidth.value * 2}px)`,
  backgroundSize: `${dayWidth.value * 7}px 100%`,
  backgroundPositionX: `${weekendOffsetPx.value}px`,
  backgroundRepeat: 'repeat-x'
}))

interface ChipLayout {
  id: number
  name: string
  left: number
  top: number
  width: number
  color: string
  done: boolean
  overdue: boolean
  title: string
}

interface RowLayout {
  row: TimelineRow
  height: number
  bar: ClippedBar
  tail: ClippedBar | null
  chips: ChipLayout[]
}

const layouts = computed<RowLayout[]>(() => {
  const dw = dayWidth.value
  const chipWidth = props.zoom === 'month' ? Math.min(dw - 8, 96) : 26
  return props.rows.map((row) => {
    const bar = clipBar(row.project.startDate, row.project.plannedEndDate,
      props.viewFrom, props.viewTo, dw)
    const tail = row.project.overdue
      ? clipBar(today, row.project.plannedEndDate, props.viewFrom, props.viewTo, dw)
      : null
    const groups = groupMilestonesByDate(
      row.milestones.map((m) => ({ date: m.plannedDate, milestone: m })))
    const chips: ChipLayout[] = []
    let maxStack = 1
    for (const [date, entries] of Object.entries(groups)) {
      maxStack = Math.max(maxStack, entries.length)
      entries.forEach((entry, slot) => {
        const m = entry.milestone
        const overdue = m.status === 'PENDING' && parseDate(date).isBefore(parseDate(today))
        const left = props.zoom === 'month'
          ? dateToX(date, props.viewFrom, dw) + Math.max(2, (dw - chipWidth) / 2)
          : dateToX(date, props.viewFrom, dw) + 1
        chips.push({
          id: m.id,
          name: m.name,
          left,
          top: 30 + slot * 24,
          width: chipWidth,
          color: m.type.color || 'var(--pms-muted)',
          done: m.status === 'DONE',
          overdue,
          title: `${m.name} · ${date} · ${MILESTONE_STATUS_LABELS[m.status]} · 重要性 ${m.importance}`
        })
      })
    }
    return {
      row,
      height: Math.max(76, 40 + maxStack * 24),
      bar,
      tail,
      chips
    }
  })
})

function applyRange() {
  if (!range.value || range.value.length !== 2) {
    return
  }
  const [from, to] = range.value
  if (!from || !to) {
    return
  }
  emitUpdate(from, to)
}

function emitUpdate(from: string, to: string) {
  const start = parseDate(from).isAfter(parseDate(to)) ? to : from
  const end = parseDate(from).isAfter(parseDate(to)) ? from : to
  emit('update-range', { from: start, to: end })
}

function scrollToToday() {
  const el = scrollEl.value
  if (!el || !todayInView.value) {
    return
  }
  const target = todayX.value - Math.max(0, (el.clientWidth - PROJECT_COL_WIDTH) / 2)
  el.scrollTo({ left: Math.max(0, target), behavior: 'smooth' })
}

watch(() => props.viewFrom + props.viewTo, () => {
  void nextTick(() => {
    if (scrollEl.value && scrollEl.value.scrollLeft > scrollEl.value.scrollWidth) {
      scrollEl.value.scrollLeft = 0
    }
  })
})

onMounted(() => {
  void nextTick(() => {
    const el = scrollEl.value
    if (!el || !todayInView.value) {
      return
    }
    const target = todayX.value - Math.max(0, (el.clientWidth - PROJECT_COL_WIDTH) / 2)
    el.scrollLeft = Math.max(0, target)
  })
})
</script>

<style scoped lang="scss">
.timeline {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.tl-toolbar {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 16px;
  border-bottom: 1px solid var(--pms-border);
  background: var(--pms-surface);
  flex-wrap: wrap;
}

.range-picker {
  width: 250px;
}

.zoom-group {
  margin-left: 4px;
}

.toolbar-meta {
  margin-left: auto;
  font-size: 12px;
  color: var(--pms-muted);
}

.timeline-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
  background: var(--pms-surface-2);
}

.timeline-body {
  position: relative;
  min-width: 100%;
}

.tl-header {
  position: sticky;
  top: 0;
  z-index: 9;
  display: flex;
  height: 62px;
  background: var(--pms-surface);
  border-bottom: 1px solid var(--pms-border);
}

.corner {
  position: sticky;
  left: 0;
  z-index: 12;
  width: 250px;
  flex: 0 0 250px;
  display: flex;
  align-items: flex-end;
  padding: 0 14px 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--pms-muted);
  background: var(--pms-surface);
  border-right: 1px solid var(--pms-border);
  box-sizing: border-box;
}

.head-track {
  position: relative;
  flex: 0 0 auto;
}

.month-row {
  position: relative;
  height: 26px;
  border-bottom: 1px solid var(--pms-line-soft);
}

.month-cell {
  position: absolute;
  top: 0;
  height: 26px;
  line-height: 26px;
  padding-left: 8px;
  font-size: 12px;
  font-weight: 600;
  color: var(--pms-text);
  border-left: 1px solid var(--pms-border);
  box-sizing: border-box;
  white-space: nowrap;
  overflow: hidden;
}

.tick-row {
  position: relative;
  height: 36px;
}

.tick {
  position: absolute;
  top: 0;
  height: 36px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border-left: 1px solid var(--pms-line-soft);
  box-sizing: border-box;
  font-size: 11px;
  color: var(--pms-muted);
}

.tick.weekend {
  background: var(--pms-fill-soft);
}

.tick.today {
  background: var(--pms-danger-soft);
  color: var(--pms-danger);
  font-weight: 700;
}

.tick-label {
  line-height: 14px;
}

.tick-sub {
  line-height: 12px;
  font-size: 10px;
  color: var(--pms-muted-light);
}

.tick.today .tick-sub {
  color: var(--pms-danger);
}

.tl-row {
  display: flex;
  border-bottom: 1px solid var(--pms-line-soft);
}

.project-cell {
  position: sticky;
  left: 0;
  z-index: 6;
  width: 250px;
  flex: 0 0 250px;
  padding: 8px 12px;
  box-sizing: border-box;
  background: var(--pms-surface);
  border-right: 1px solid var(--pms-border);
  overflow: hidden;
  cursor: pointer;
}

.project-cell:hover {
  background: var(--pms-fill-soft);
}

.project-cell.selected {
  background: var(--pms-primary-soft);
  box-shadow: inset 3px 0 0 var(--pms-primary);
}

.pc-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--pms-text-strong);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pc-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 4px;
  overflow: hidden;
}

.pc-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  flex: 0 0 6px;
}

.pc-type {
  font-size: 11px;
  color: var(--pms-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.pc-dates {
  margin-top: 4px;
  font-size: 11px;
  color: var(--pms-muted);
}

.pc-dates.overdue {
  color: var(--pms-danger);
}

.pc-progress {
  margin-top: 5px;
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 10px;
  color: var(--pms-muted-light);
}

.pc-progress :deep(.el-progress) {
  flex: 1;
}

.track {
  position: relative;
  flex: 0 0 auto;
  background-repeat: repeat-x;
}

.track::before {
  content: '';
  position: absolute;
  inset: 0;
  background-image: repeating-linear-gradient(
    to right,
    var(--pms-line-soft) 0,
    var(--pms-line-soft) 1px,
    transparent 1px,
    transparent var(--grid-step)
  );
  pointer-events: none;
}

.project-bar {
  position: absolute;
  top: 13px;
  height: 8px;
  border-radius: 4px;
  opacity: 0.78;
  min-width: 4px;
}

.project-bar.continues-left {
  border-top-left-radius: 0;
  border-bottom-left-radius: 0;
}

.project-bar.continues-right {
  border-top-right-radius: 0;
  border-bottom-right-radius: 0;
}

.overdue-tail {
  position: absolute;
  top: 13px;
  height: 8px;
  background: var(--pms-danger);
  border-radius: 0 4px 4px 0;
  min-width: 3px;
}

.ms-chip {
  position: absolute;
  height: 21px;
  border-radius: 11px;
  color: var(--pms-on-primary);
  font-size: 11px;
  line-height: 21px;
  padding: 0 7px;
  box-sizing: border-box;
  overflow: hidden;
  cursor: pointer;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.22);
  white-space: nowrap;
  z-index: 2;
}

.ms-chip:hover {
  filter: brightness(1.08);
}

.ms-chip.done {
  opacity: 0.55;
}

.ms-chip.overdue {
  box-shadow: 0 0 0 2px var(--pms-danger);
}

.ms-chip.selected {
  box-shadow: 0 0 0 2px var(--pms-text-strong);
  z-index: 3;
}

.ms-chip.compact {
  padding: 0;
  border-radius: 6px;
}

.chip-text {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ms-chip.compact .chip-text {
  font-size: 0;
}

.today-line {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 2px;
  background: var(--pms-danger);
  opacity: 0.85;
  z-index: 1;
  pointer-events: none;
}

.tl-empty {
  position: sticky;
  left: 0;
  width: 100%;
  padding: 48px 0;
}
</style>
