<template>
  <div class="timeline" :class="{ resizing: isResizing }">
    <div class="tl-toolbar">
      <div class="zoom-control" title="滚轮缩放 · Ctrl/⌘+滚轮任意位置">
        <el-button size="small" :icon="Minus" aria-label="缩小" @click="stepZoom(1 / ZOOM_FACTOR)" />
        <el-slider
          :model-value="sliderValue"
          :min="0"
          :max="100"
          :step="1"
          :show-tooltip="false"
          class="zoom-slider"
          @input="onSliderInput"
        />
        <el-button size="small" :icon="Plus" aria-label="放大" @click="stepZoom(ZOOM_FACTOR)" />
        <span class="zoom-unit">{{ scaleLabel }}</span>
      </div>

      <el-button-group class="zoom-group">
        <el-button
          v-for="preset in ZOOM_PRESETS"
          :key="preset.unit"
          size="small"
          :type="scaleUnit === preset.unit ? 'primary' : 'info'"
          @click="choosePreset(preset)"
        >
          {{ preset.label }}
        </el-button>
      </el-button-group>

      <el-button size="small" @click="centerToday">今天</el-button>
      <el-button size="small" @click="$emit('reset-view')">重置视野</el-button>

      <div class="tl-importance">
        <span>重要性 ≥ {{ importanceThreshold }}</span>
        <el-slider
          :model-value="importanceThreshold"
          :min="1"
          :max="5"
          :step="1"
          :show-tooltip="false"
          class="importance-slider"
          @update:model-value="onImportance"
        />
      </div>

      <el-button
        size="small"
        text
        class="cards-toggle"
        :class="{ 'is-on': nodeCardsVisible }"
        @click="$emit('toggle-node-cards')"
      >
        <el-icon><Grid /></el-icon>
        <span>节点卡片</span>
      </el-button>

      <span class="toolbar-meta">共 {{ projectCount }} 个项目 · {{ milestoneCount }} 个节点</span>
    </div>

    <div ref="scrollEl" class="board-scroll" v-loading="loading">
      <div class="board" :style="{ width: `${leftWidth + timelineWidth}px` }">
        <div class="board-head">
          <div class="corner" :style="leftStyle">
            <span class="corner-title">项目 / 节点</span>
            <span class="corner-sub">负责人 · 进度</span>
            <span
              class="resizer"
              title="拖拽调整左列宽度"
              @pointerdown="startResize"
            />
          </div>
          <div class="head-track" :style="{ width: `${timelineWidth}px` }">
            <div class="tier-row">
              <div
                v-for="group in topGroups"
                :key="group.key"
                class="tier-cell"
                :style="{ left: `${group.left}px`, width: `${group.width}px` }"
              >
                {{ group.label }}
              </div>
            </div>
            <div class="tick-row">
              <div
                v-for="tick in ticks"
                :key="tick.key"
                class="tick"
                :class="{
                  weekend: tick.isWeekend,
                  today: tick.isToday && (scaleUnit === 'day' || scaleUnit === 'hour')
                }"
                :style="{ left: `${tick.left}px`, width: `${tick.width}px` }"
              >
                <span class="tick-label">{{ tick.label }}</span>
                <span v-if="tick.subLabel" class="tick-sub">{{ tick.subLabel }}</span>
              </div>
            </div>
          </div>
        </div>

        <div
          v-if="gridLines.length"
          class="grid-overlay"
          :style="gridOverlayStyle"
        >
          <span
            v-for="left in gridLines"
            :key="left"
            class="grid-line"
            :style="{ left: `${left}px` }"
          />
        </div>

        <div v-if="!rows.length" class="board-empty" :style="{ paddingLeft: `${leftWidth}px` }">
          <el-empty description="当前视野内没有项目，试试调整筛选或时间范围" :image-size="72" />
        </div>

        <div
          v-for="layout in layoutRows"
          :key="layout.row.key"
          class="brow"
          :class="rowClass(layout.row)"
          :style="{ height: `${layout.height}px` }"
          @click="onRowClick(layout.row)"
          @dblclick="onRowDblClick(layout.row)"
        >
          <div class="cell" :style="leftStyle">
            <template v-if="layout.row.kind === 'visibility'">
              <el-icon class="folder-caret" :class="{ collapsed: isGroupCollapsed(layout.row.key) }">
                <ArrowDown />
              </el-icon>
              <el-icon v-if="layout.row.visibility === 'PRIVATE'" class="vis-icon"><Lock /></el-icon>
              <span class="folder-name">{{ layout.row.label }}</span>
              <span class="folder-count">{{ layout.row.count }}</span>
            </template>

            <template v-else-if="layout.row.kind === 'folder'">
              <el-icon class="folder-caret" :class="{ collapsed: isGroupCollapsed(layout.row.key) }">
                <ArrowDown />
              </el-icon>
              <span class="folder-name">{{ layout.row.label }}</span>
              <span class="folder-count">{{ layout.row.count }}</span>
            </template>

            <template v-else-if="layout.row.kind === 'project'">
              <div class="line line-1">
                <button
                  type="button"
                  class="caret-btn"
                  :aria-label="layout.row.expanded ? '收起节点' : '展开节点'"
                  @click.stop="$emit('toggle-project', layout.row.project.id)"
                >
                  <el-icon :class="{ collapsed: !layout.row.expanded }"><ArrowDown /></el-icon>
                </button>
                <span
                  class="type-dot"
                  :style="{ background: layout.row.project.type.color || 'var(--pms-muted)' }"
                />
                <span class="project-name" :title="layout.row.project.name">
                  {{ layout.row.project.name }}
                </span>
                <span v-if="!layout.row.timeline" class="chip chip-muted">视野外</span>
                <button
                  v-if="layout.row.timeline?.project.canManage"
                  type="button"
                  class="row-action"
                  title="新建子项目"
                  aria-label="新建子项目"
                  @click.stop="$emit('create-subproject', layout.row.project.id)"
                >
                  <el-icon><Plus /></el-icon>
                </button>
                <button
                  type="button"
                  class="detail-btn"
                  @click.stop="$emit('open-project', layout.row.project.id)"
                >
                  详情
                </button>
              </div>
              <div class="line line-2">
                <el-tag
                  size="small"
                  :type="PROJECT_STATUS_TAG[layout.row.project.status]"
                  effect="light"
                >
                  {{ PROJECT_STATUS_LABELS[layout.row.project.status] }}
                </el-tag>
                <span class="type-label">{{ layout.row.project.type.label }}</span>
                <span
                  v-for="tag in (layout.row.project.tags ?? []).slice(0, 2)"
                  :key="tag"
                  class="tag-chip"
                >
                  {{ tag }}
                </span>
                <span class="owner" :title="layout.row.project.owner?.displayName">
                  {{ layout.row.project.owner?.displayName || '未指定负责人' }}
                </span>
              </div>
              <div class="line line-3">
                <el-progress
                  :percentage="layout.row.project.progress ?? 0"
                  :stroke-width="4"
                  :show-text="false"
                  :color="progressColor(layout.row.project.progress ?? 0)"
                  class="row-progress"
                />
                <span class="progress-text">
                  {{ layout.row.project.milestoneDone }}/{{ layout.row.project.milestoneTotal }}
                  · {{ layout.row.project.progress ?? 0 }}%
                </span>
              </div>
            </template>

            <template v-else-if="layout.row.kind === 'subproject'">
              <span class="sub-color" :style="{ background: layout.row.color }" />
              <span class="sub-name" :title="layout.row.subProject.name">
                {{ layout.row.subProject.name }}
              </span>
              <span class="sub-dates">
                {{ layout.row.subProject.startDate.slice(5) }} ~
                {{ layout.row.subProject.endDate.slice(5) }}
              </span>
              <el-icon v-if="layout.row.canManage" class="sub-edit"><EditPen /></el-icon>
            </template>

            <template v-else-if="layout.row.kind === 'milestone'">
              <span
                class="ms-dot"
                :class="{
                  done: layout.row.milestone.status === 'DONE',
                  canceled: layout.row.milestone.status === 'CANCELED',
                  overdue: layout.row.overdue
                }"
                :style="{ background: layout.row.milestone.type.color || 'var(--pms-muted)' }"
              />
              <span
                class="ms-name"
                :class="{ done: layout.row.milestone.status === 'DONE', canceled: layout.row.milestone.status === 'CANCELED' }"
                :title="layout.row.milestone.name"
              >
                {{ layout.row.milestone.name }}
              </span>
              <span class="ms-owner">{{ layout.row.milestone.owner?.displayName }}</span>
              <span class="ms-date" :class="{ overdue: layout.row.overdue }">
                {{ layout.row.milestone.plannedDate.slice(5) }}
              </span>
            </template>

            <template v-else-if="layout.row.kind === 'milestone-loading'">
              <span class="loading-text">加载节点…</span>
            </template>

            <template v-else>
              <el-button text size="small" :disabled="loading" @click.stop="$emit('load-more')">
                加载更多（已显示 {{ layout.row.shown }} / 共 {{ layout.row.total }}）
              </el-button>
            </template>
          </div>

          <div class="track" :style="trackStyle" :class="{ 'no-grid': !gridStep }">
            <template v-if="layout.row.kind === 'project'">
              <div
                v-if="layout.bar && layout.bar.visible"
                class="bar"
                :class="{
                  'continues-left': layout.bar.continuesLeft,
                  'continues-right': layout.bar.continuesRight,
                  done: layout.row.project.status === 'COMPLETED',
                  terminated: layout.row.project.status === 'TERMINATED'
                }"
                :style="{
                  left: `${layout.bar.left}px`,
                  width: `${layout.bar.width}px`,
                  background: barTrackColor(layout.row.project.type.color)
                }"
                @mouseenter="showProjectHover($event, layout.row)"
                @mouseleave="hover = null"
              />
              <div
                v-if="layout.fill && layout.fill.visible"
                class="bar-fill"
                :style="{
                  left: `${layout.fill.left}px`,
                  width: `${layout.fill.width}px`,
                  background: layout.row.project.type.color || 'var(--pms-primary)'
                }"
              />
              <div
                v-if="layout.tail && layout.tail.visible"
                class="bar-tail"
                :style="{ left: `${layout.tail.left}px`, width: `${layout.tail.width}px` }"
              />
              <span
                v-for="dot in layout.dots"
                :key="dot.id"
                class="ms-marker-dot"
                :class="{ done: dot.done, overdue: dot.overdue }"
                :style="{ left: `${dot.left}px`, top: `${dot.top}px`, background: dot.color }"
                @click.stop="$emit('select-milestone', dot.id, layout.row.project.id)"
                @mouseenter="showMilestoneHover($event, dot)"
                @mouseleave="hover = null"
              />
            </template>

            <template v-else-if="layout.row.kind === 'subproject'">
              <div
                v-if="layout.subBar && layout.subBar.visible"
                class="sub-bar"
                :class="{
                  'continues-left': layout.subBar.continuesLeft,
                  'continues-right': layout.subBar.continuesRight
                }"
                :style="{
                  left: `${layout.subBar.left}px`,
                  width: `${layout.subBar.width}px`,
                  background: layout.row.color
                }"
                @mouseenter="showSubProjectHover($event, layout.row)"
                @mouseleave="hover = null"
              />
            </template>

            <template v-else-if="layout.row.kind === 'milestone'">
              <span
                v-if="layout.markerVisible"
                class="ms-diamond"
                :class="{
                  done: layout.row.milestone.status === 'DONE',
                  canceled: layout.row.milestone.status === 'CANCELED',
                  overdue: layout.row.overdue
                }"
                :style="{ left: `${layout.markerLeft}px`, background: layout.row.milestone.type.color || 'var(--pms-muted)' }"
              />
            </template>

            <span
              v-if="todayInView"
              class="today-line"
              :style="{ left: `${todayLeft}px` }"
            />
          </div>
        </div>
      </div>
    </div>

    <div
      v-if="hover"
      class="hover-card"
      :style="{ left: `${hover.x}px`, top: `${hover.y}px` }"
    >
      <div class="hc-title">{{ hover.title }}</div>
      <div v-for="line in hover.lines" :key="line" class="hc-line">{{ line }}</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ArrowDown, EditPen, Grid, Lock, Minus, Plus } from '@element-plus/icons-vue'
import type { TimelineRow, TimelineSubProject } from '@/types'
import { rowHeight, type BoardRow } from './boardRows'
import {
  SCALE_LABELS,
  ZOOM_PRESETS,
  buildTicks,
  buildTopGroups,
  clampPxPerDay,
  clipBar,
  dateToX,
  gridStepFor,
  pxFromSlider,
  sliderFromPx,
  topGroupUnit,
  unitFor,
  weekendOffset,
  type ClippedBar,
  type ScaleUnit,
  type ZoomPreset
} from './timelineMath'
import { addDays, diffDays, parseDate, todayString } from '@/utils/date'
import {
  MILESTONE_STATUS_LABELS,
  PROJECT_STATUS_LABELS,
  PROJECT_STATUS_TAG
} from '@/constants'

const LEFT_WIDTH_KEY = 'pms.board.leftWidth'
const HEADER_HEIGHT = 56
const ZOOM_FACTOR = 1.25

const props = defineProps<{
  rows: BoardRow[]
  viewFrom: string
  viewTo: string
  pxPerDay: number
  selectedProjectId: number | null
  selectedMilestoneId: number | null
  importanceThreshold: number
  nodeCardsVisible: boolean
  loading: boolean
}>()

const emit = defineEmits<{
  (e: 'select-project', id: number): void
  (e: 'open-project', id: number): void
  (e: 'toggle-project', id: number): void
  (e: 'create-subproject', projectId: number): void
  (e: 'edit-subproject', subProject: TimelineSubProject, projectId: number): void
  (e: 'select-milestone', id: number, projectId: number): void
  (e: 'reset-view'): void
  (e: 'center-today'): void
  (e: 'zoom', payload: { px: number; anchor: string }): void
  (e: 'update:importance', value: number): void
  (e: 'load-more'): void
  (e: 'toggle-node-cards'): void
}>()

const scrollEl = ref<HTMLElement | null>(null)
const today = ref(todayString())
const containerWidth = ref(0)
const isResizing = ref(false)
const collapsedGroups = ref<string[]>([])
const hover = ref<{ x: number; y: number; title: string; lines: string[] } | null>(null)
/** 缩放后待回填的锚点：保持鼠标（或视野中心）所指日期不跳动。 */
let pendingScroll: { anchor: string; frac: number; offsetX: number } | null = null

let resizeObserver: ResizeObserver | null = null
let dayTimer: number | undefined

function readLeftWidth(): number | null {
  try {
    const raw = localStorage.getItem(LEFT_WIDTH_KEY)
    const parsed = raw ? Number.parseInt(raw, 10) : Number.NaN
    return Number.isFinite(parsed) ? parsed : null
  } catch {
    return null
  }
}

const leftWidthOverride = ref<number | null>(readLeftWidth())

const leftWidth = computed(() => {
  if (leftWidthOverride.value != null) {
    return leftWidthOverride.value
  }
  const base = containerWidth.value > 0 ? containerWidth.value * 0.32 : 380
  return Math.round(Math.min(560, Math.max(320, base)))
})

const leftStyle = computed(() => ({
  width: `${leftWidth.value}px`,
  flex: `0 0 ${leftWidth.value}px`
}))

const dayWidth = computed(() => props.pxPerDay)
const spanDays = computed(() =>
  Math.max(1, parseDate(props.viewTo).diff(parseDate(props.viewFrom), 'day') + 1))
const scaleUnit = computed<ScaleUnit>(() => unitFor(props.pxPerDay, spanDays.value))
const scaleLabel = computed(() => SCALE_LABELS[scaleUnit.value])
const sliderValue = computed(() => sliderFromPx(props.pxPerDay))

const timelineWidth = computed(() => spanDays.value * dayWidth.value)

const topGroups = computed(() =>
  buildTopGroups(props.viewFrom, props.viewTo, dayWidth.value, topGroupUnit(scaleUnit.value)))

const ticks = computed(() =>
  buildTicks(props.viewFrom, props.viewTo, scaleUnit.value, dayWidth.value, today.value))

const gridStep = computed(() => gridStepFor(scaleUnit.value, dayWidth.value))

const gridLines = computed(() =>
  gridStep.value == null
    ? ticks.value.map((tick) => tick.left).filter((left) => left > 0)
    : [])

const weekendOffsetPx = computed(() => weekendOffset(props.viewFrom, dayWidth.value))

const trackStyle = computed(() => {
  const width = `${timelineWidth.value}px`
  if (gridStep.value == null) {
    return { width }
  }
  const dw = dayWidth.value
  const style: Record<string, string> = {
    width,
    '--grid-step': `${gridStep.value}px`
  }
  if (scaleUnit.value === 'day' || scaleUnit.value === 'hour') {
    style.backgroundImage =
      `linear-gradient(to right, var(--pms-weekend) 0, var(--pms-weekend) ${dw * 2}px, transparent ${dw * 2}px)`
    style.backgroundSize = `${dw * 7}px 100%`
    style.backgroundPositionX = `${weekendOffsetPx.value}px`
    style.backgroundRepeat = 'repeat-x'
  }
  return style
})

const todayInView = computed(() =>
  !parseDate(today.value).isBefore(parseDate(props.viewFrom))
  && !parseDate(today.value).isAfter(parseDate(props.viewTo)))

const todayLeft = computed(() => {
  const base = dateToX(today.value, props.viewFrom, dayWidth.value)
  if (scaleUnit.value === 'hour') {
    const now = new Date()
    return base + ((now.getHours() + now.getMinutes() / 60) / 24) * dayWidth.value
  }
  return base + dayWidth.value / 2
})

const projectCount = computed(() =>
  props.rows.reduce((count, row) => (row.kind === 'project' ? count + 1 : count), 0))

const milestoneCount = computed(() =>
  props.rows.reduce((count, row) =>
    (row.kind === 'project' ? count + (row.timeline?.milestones.length ?? 0) : count), 0))

/** 折叠按路径生效：收起「私人项目」会连同其下的目录与项目一起隐藏。 */
const visibleRows = computed<BoardRow[]>(() => {
  if (!collapsedGroups.value.length) {
    return props.rows
  }
  const collapsed = new Set(collapsedGroups.value)
  return props.rows.filter((row) => {
    if (row.kind === 'visibility' || row.kind === 'more') {
      return true
    }
    return !row.path.some((key) => collapsed.has(key))
  })
})

interface DotLayout {
  id: number
  left: number
  top: number
  color: string
  done: boolean
  overdue: boolean
  title: string
  lines: string[]
}

interface RowLayout {
  row: BoardRow
  height: number
  bar: ClippedBar | null
  fill: ClippedBar | null
  tail: ClippedBar | null
  subBar: ClippedBar | null
  dots: DotLayout[]
  markerLeft: number
  markerVisible: boolean
}

function progressFill(project: { startDate: string; plannedEndDate: string; progress?: number },
                      dw: number): ClippedBar | null {
  const pct = project.progress ?? 0
  if (pct <= 0) {
    return null
  }
  if (pct >= 100) {
    return clipBar(project.startDate, project.plannedEndDate,
      props.viewFrom, props.viewTo, dw)
  }
  const span = parseDate(project.plannedEndDate).diff(parseDate(project.startDate), 'day') + 1
  const doneDays = Math.max(1, Math.round((span * pct) / 100))
  const progressEnd = addDays(project.startDate, doneDays - 1)
  return clipBar(project.startDate, progressEnd, props.viewFrom, props.viewTo, dw)
}

function buildDots(row: TimelineRow, dw: number): DotLayout[] {
  const lanes = new Map<string, number>()
  const dots: DotLayout[] = []
  for (const milestone of row.milestones) {
    // 与展开行、节点卡片共用同一重要性阈值，避免概览与明细不一致。
    if ((milestone.importance ?? 0) < props.importanceThreshold) {
      continue
    }
    const left = dateToX(milestone.plannedDate, props.viewFrom, dw) + dw / 2
    if (left < -10 || left > timelineWidth.value + 10) {
      continue
    }
    const used = lanes.get(milestone.plannedDate) ?? 0
    lanes.set(milestone.plannedDate, used + 1)
    const overdue = milestone.status === 'PENDING'
      && parseDate(milestone.plannedDate).isBefore(parseDate(today.value))
    dots.push({
      id: milestone.id,
      left,
      top: 36 + (used % 3) * 10,
      color: milestone.type.color || 'var(--pms-muted)',
      done: milestone.status === 'DONE',
      overdue,
      title: milestone.name,
      lines: [
        `${milestone.plannedDate} · ${MILESTONE_STATUS_LABELS[milestone.status]}`,
        `${milestone.type.label} · 重要性 ${milestone.importance}`,
        milestone.owner?.displayName ?? '未指定负责人'
      ]
    })
  }
  return dots
}

const layoutRows = computed<RowLayout[]>(() => {
  const dw = dayWidth.value
  return visibleRows.value.map((row) => {
    const height = rowHeight(row)
    if (row.kind === 'project') {
      const project = row.project
      return {
        row,
        height,
        bar: clipBar(project.startDate, project.plannedEndDate,
          props.viewFrom, props.viewTo, dw),
        fill: progressFill(project, dw),
        tail: project.overdue
          ? clipBar(today.value, project.plannedEndDate, props.viewFrom, props.viewTo, dw)
          : null,
        subBar: null,
        dots: row.timeline ? buildDots(row.timeline, dw) : [],
        markerLeft: 0,
        markerVisible: false
      }
    }
    if (row.kind === 'subproject') {
      return {
        row,
        height,
        bar: null,
        fill: null,
        tail: null,
        subBar: clipBar(row.subProject.startDate, row.subProject.endDate,
          props.viewFrom, props.viewTo, dw),
        dots: [],
        markerLeft: 0,
        markerVisible: false
      }
    }
    if (row.kind === 'milestone') {
      const markerLeft = dateToX(row.milestone.plannedDate, props.viewFrom, dw) + dw / 2
      return {
        row,
        height,
        bar: null,
        fill: null,
        tail: null,
        subBar: null,
        dots: [],
        markerLeft,
        markerVisible: markerLeft >= 0 && markerLeft <= timelineWidth.value
      }
    }
    return {
      row,
      height,
      bar: null,
      fill: null,
      tail: null,
      subBar: null,
      dots: [],
      markerLeft: 0,
      markerVisible: false
    }
  })
})

const gridOverlayStyle = computed(() => ({
  left: `${leftWidth.value}px`,
  top: `${HEADER_HEIGHT}px`,
  width: `${timelineWidth.value}px`,
  height: `${layoutRows.value.reduce((sum, layout) => sum + layout.height, 0)}px`
}))

function barTrackColor(color?: string | null): string {
  return `color-mix(in srgb, ${color || 'var(--pms-primary)'} 24%, transparent)`
}

function isGroupCollapsed(key: string): boolean {
  return collapsedGroups.value.includes(key)
}

function toggleGroup(key: string) {
  collapsedGroups.value = isGroupCollapsed(key)
    ? collapsedGroups.value.filter((item) => item !== key)
    : [...collapsedGroups.value, key]
}

function rowClass(row: BoardRow) {
  return {
    'brow-visibility': row.kind === 'visibility',
    'brow-folder': row.kind === 'folder',
    'brow-project': row.kind === 'project',
    'brow-subproject': row.kind === 'subproject',
    'can-edit': row.kind === 'subproject' && row.canManage,
    'brow-milestone': row.kind === 'milestone',
    'brow-loading': row.kind === 'milestone-loading',
    'brow-more': row.kind === 'more',
    selected: row.kind === 'project' && row.project.id === props.selectedProjectId,
    'ms-selected': row.kind === 'milestone' && row.milestone.id === props.selectedMilestoneId
  }
}

function onRowClick(row: BoardRow) {
  if (row.kind === 'project') {
    emit('select-project', row.project.id)
  } else if (row.kind === 'subproject') {
    if (row.canManage) {
      emit('edit-subproject', row.subProject, row.projectId)
    }
  } else if (row.kind === 'milestone') {
    emit('select-milestone', row.milestone.id, row.projectId)
  } else if (row.kind === 'visibility' || row.kind === 'folder') {
    toggleGroup(row.key)
  } else if (row.kind === 'more') {
    emit('load-more')
  }
}

function onRowDblClick(row: BoardRow) {
  if (row.kind === 'project') {
    emit('open-project', row.project.id)
  }
}

function progressColor(progress: number): string {
  if (progress >= 100) {
    return 'var(--pms-success)'
  }
  if (progress >= 60) {
    return 'var(--pms-primary)'
  }
  return 'var(--pms-warning)'
}

function onImportance(value: number | number[]) {
  emit('update:importance', Array.isArray(value) ? value[0] : value)
}

function chartViewport(el: HTMLElement): number {
  return Math.max(120, el.clientWidth - leftWidth.value)
}

/** 可见图表区域中心对应的日期，作为滑块/按钮缩放的锚点。 */
function centerAnchor(): { anchor: string; frac: number } {
  const el = scrollEl.value
  if (!el) {
    return { anchor: props.viewFrom, frac: 0 }
  }
  const days = Math.max(0, (el.scrollLeft + chartViewport(el) / 2) / dayWidth.value)
  const base = Math.floor(days)
  return { anchor: addDays(props.viewFrom, base), frac: days - base }
}

/** 缩放只上报「目标比例 + 锚点日期」，视野跨度由 store 按比例重算。 */
function emitZoom(px: number, anchor: string, frac: number, offsetX: number) {
  const next = clampPxPerDay(px)
  if (Math.abs(next - props.pxPerDay) < 0.001) {
    return
  }
  pendingScroll = { anchor, frac, offsetX }
  emit('zoom', { px: next, anchor })
  void nextTick(() => requestAnimationFrame(applyPendingScroll))
}

function applyPendingScroll() {
  if (!pendingScroll) {
    return
  }
  const { anchor, frac, offsetX } = pendingScroll
  pendingScroll = null
  const el = scrollEl.value
  if (!el) {
    return
  }
  const viewport = chartViewport(el)
  // 用锚点在「新视野」中的实际位置回填，避免按范围中心推算带来的半天漂移。
  const anchorLeft = diffDays(anchor, props.viewFrom) * dayWidth.value + frac * dayWidth.value
  const target = anchorLeft - viewport / 2 - offsetX
  el.scrollTo({ left: Math.max(0, Math.min(target, el.scrollWidth - el.clientWidth)) })
}

function onWheel(event: WheelEvent) {
  const el = scrollEl.value
  if (!el) {
    return
  }
  const target = event.target as HTMLElement | null
  const overLeft = !!target?.closest('.cell, .corner')
  // 左列默认保留正常纵向滚动，仅 Ctrl/⌘+滚轮缩放。
  if (overLeft && !(event.ctrlKey || event.metaKey)) {
    return
  }
  // 图表区：Shift / 纯横向滚轮交给浏览器。
  if (!overLeft && (event.shiftKey || Math.abs(event.deltaY) < 1)) {
    return
  }
  const factor = Math.min(2, Math.max(0.5, Math.exp(-event.deltaY * 0.0015)))
  const next = clampPxPerDay(props.pxPerDay * factor)
  if (Math.abs(next - props.pxPerDay) < 0.001) {
    return
  }
  event.preventDefault()
  if (overLeft) {
    // 左列上缩放没有「鼠标指向的时间」，以图表中心为锚点。
    const center = centerAnchor()
    emitZoom(next, center.anchor, center.frac, 0)
    return
  }
  const rect = el.getBoundingClientRect()
  const viewport = chartViewport(el)
  const pointerOffset = event.clientX - rect.left - leftWidth.value
  const offsetX = Math.min(viewport / 2, Math.max(-viewport / 2, pointerOffset - viewport / 2))
  const days = Math.max(0, (el.scrollLeft + pointerOffset) / dayWidth.value)
  const base = Math.floor(days)
  emitZoom(next, addDays(props.viewFrom, base), days - base, offsetX)
}

function onSliderInput(value: number | number[]) {
  const raw = Array.isArray(value) ? value[0] : value
  const { anchor, frac } = centerAnchor()
  emitZoom(pxFromSlider(raw), anchor, frac, 0)
}

function stepZoom(factor: number) {
  const { anchor, frac } = centerAnchor()
  emitZoom(props.pxPerDay * factor, anchor, frac, 0)
}

function choosePreset(preset: ZoomPreset) {
  const { anchor, frac } = centerAnchor()
  emitZoom(preset.pxPerDay, anchor, frac, 0)
}

function showProjectHover(event: MouseEvent, row: BoardRow) {
  if (row.kind !== 'project') {
    return
  }
  const project = row.project
  placeHover(event, project.name, [
    `${project.type.label} · ${PROJECT_STATUS_LABELS[project.status]}`,
    `${project.startDate} ~ ${project.plannedEndDate}`,
    `进度 ${project.progress ?? 0}% · 节点 ${project.milestoneDone}/${project.milestoneTotal}`,
    project.owner?.displayName ?? '未指定负责人'
  ])
}

function showMilestoneHover(event: MouseEvent, dot: DotLayout) {
  placeHover(event, dot.title, dot.lines)
}

function showSubProjectHover(event: MouseEvent, row: BoardRow) {
  if (row.kind !== 'subproject') {
    return
  }
  placeHover(event, row.subProject.name, [
    `${row.subProject.startDate} ~ ${row.subProject.endDate}`,
    row.canManage ? '点击编辑子项目' : ''
  ].filter((line) => !!line))
}

function placeHover(event: MouseEvent, title: string, lines: string[]) {
  const width = 280
  const x = Math.max(12, Math.min(event.clientX + 14, window.innerWidth - width - 12))
  const y = Math.max(12, Math.min(event.clientY + 18, window.innerHeight - 150))
  hover.value = { x, y, title, lines }
}

/** 今天：保持缩放与跨度不变，把今日置于图表区正中央。 */
function centerToday() {
  emit('center-today')
  void nextTick(() => requestAnimationFrame(() => {
    const el = scrollEl.value
    if (!el) {
      return
    }
    const viewport = chartViewport(el)
    // 以今日线的真实位置居中（小时刻度下今日线含当前时刻，不一定是范围中心）。
    el.scrollTo({
      left: Math.max(0, todayLeft.value - viewport / 2),
      behavior: 'smooth'
    })
  }))
}

function startResize(event: PointerEvent) {
  event.preventDefault()
  const target = event.currentTarget as HTMLElement
  const startX = event.clientX
  const startWidth = leftWidth.value
  const maxWidth = Math.max(320, Math.min(640, containerWidth.value - 240))
  isResizing.value = true
  target.setPointerCapture(event.pointerId)

  const move = (moveEvent: PointerEvent) => {
    leftWidthOverride.value = Math.round(
      Math.min(maxWidth, Math.max(300, startWidth + moveEvent.clientX - startX)))
  }
  const finish = () => {
    isResizing.value = false
    target.removeEventListener('pointermove', move)
    target.removeEventListener('pointerup', finish)
    target.removeEventListener('pointercancel', finish)
    try {
      localStorage.setItem(LEFT_WIDTH_KEY, String(leftWidth.value))
    } catch {
      // 隐私模式下忽略
    }
  }
  target.addEventListener('pointermove', move)
  target.addEventListener('pointerup', finish)
  target.addEventListener('pointercancel', finish)
}

watch(() => [props.viewFrom, props.viewTo] as const, () => {
  void nextTick(() => {
    const el = scrollEl.value
    if (el && el.scrollLeft > el.scrollWidth - el.clientWidth) {
      el.scrollLeft = Math.max(0, el.scrollWidth - el.clientWidth)
    }
  })
})

function onWheelListener(event: WheelEvent) {
  onWheel(event)
}

onMounted(() => {
  resizeObserver = new ResizeObserver((entries) => {
    const entry = entries[0]
    if (entry && Math.abs(entry.contentRect.width - containerWidth.value) >= 2) {
      containerWidth.value = entry.contentRect.width
    }
  })
  if (scrollEl.value) {
    resizeObserver.observe(scrollEl.value)
    containerWidth.value = scrollEl.value.clientWidth
    scrollEl.value.addEventListener('wheel', onWheelListener, { passive: false })
  }
  dayTimer = window.setInterval(() => {
    today.value = todayString()
  }, 60_000)

  // 初始视野：今日居中（范围为缩放推导的跨度）。
  void nextTick(() => {
    const el = scrollEl.value
    if (!el) {
      return
    }
    const viewport = chartViewport(el)
    el.scrollLeft = Math.max(0, todayLeft.value - viewport / 2)
  })
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  resizeObserver = null
  if (dayTimer !== undefined) {
    window.clearInterval(dayTimer)
  }
  scrollEl.value?.removeEventListener('wheel', onWheelListener)
})
</script>

<style scoped lang="scss">
.timeline {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  background: var(--pms-surface);
}

.timeline.resizing {
  user-select: none;
  cursor: col-resize;
}

/* ---------------- 工具栏 ---------------- */
.tl-toolbar {
  flex: 0 0 auto;
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 40px;
  padding: 4px 14px;
  border-bottom: 1px solid var(--pms-border);
  background: var(--pms-surface);
  flex-wrap: wrap;
}

.zoom-control {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0 8px;
  height: 28px;
  border: 1px solid var(--pms-border);
  border-radius: 8px;
  background: var(--pms-surface);
}

.zoom-control :deep(.el-button) {
  padding: 4px;
  height: 20px;
  width: 20px;
  border: none;
  background: transparent;
  color: var(--pms-text-secondary);
}

.zoom-control :deep(.el-button:hover) {
  background: var(--pms-fill-soft);
  color: var(--pms-text-strong);
}

.zoom-slider {
  width: 128px;
  margin: 0 2px;
}

.zoom-slider :deep(.el-slider__runway) {
  height: 4px;
}

.zoom-slider :deep(.el-slider__button) {
  width: 12px;
  height: 12px;
  border-width: 2px;
}

.zoom-unit {
  min-width: 16px;
  text-align: center;
  font-size: 12px;
  font-weight: 600;
  color: var(--pms-text-secondary);
}

.zoom-group {
  margin-left: 2px;
}

/* 未选中的尺度按钮保持克制：白底细边框，而不是 Element 默认的实心灰。 */
.zoom-group :deep(.el-button--info) {
  background: var(--pms-surface);
  border-color: var(--pms-border);
  color: var(--pms-text-secondary);
}

.zoom-group :deep(.el-button--info:hover) {
  background: var(--pms-fill-soft);
  border-color: var(--pms-border);
  color: var(--pms-text-strong);
}

.tl-importance {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-left: 6px;
  font-size: 12px;
  color: var(--pms-text-secondary);
  white-space: nowrap;
}

.importance-slider {
  width: 104px;
}

.cards-toggle {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--pms-text-secondary);
}

.cards-toggle.is-on {
  color: var(--pms-primary);
  background: var(--pms-primary-soft);
}

.toolbar-meta {
  margin-left: auto;
  font-size: 12px;
  color: var(--pms-muted);
  white-space: nowrap;
}

/* ---------------- 滚动容器 ---------------- */
.board-scroll {
  flex: 1;
  min-height: 0;
  overflow: auto;
  background: var(--pms-surface-2);
}

.board {
  position: relative;
  min-width: 100%;
}

.board-head {
  position: sticky;
  top: 0;
  z-index: 30;
  display: flex;
  height: 56px;
  background: var(--pms-surface);
  border-bottom: 1px solid var(--pms-border);
}

.corner {
  position: sticky;
  left: 0;
  z-index: 31;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 12px;
  background: var(--pms-surface);
  border-right: 1px solid var(--pms-border);
  box-sizing: border-box;
}

.corner-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--pms-text-strong);
}

.corner-sub {
  font-size: 11px;
  color: var(--pms-muted-light);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.resizer {
  position: absolute;
  top: 0;
  right: -3px;
  bottom: 0;
  width: 7px;
  cursor: col-resize;
  z-index: 2;
}

.resizer::after {
  content: '';
  position: absolute;
  top: 50%;
  left: 3px;
  width: 1px;
  height: 18px;
  margin-top: -9px;
  background: var(--pms-border);
}

.resizer:hover::after {
  background: var(--pms-primary);
}

.head-track {
  position: relative;
  flex: 0 0 auto;
}

.tier-row {
  position: relative;
  height: 26px;
  border-bottom: 1px solid var(--pms-line-soft);
}

.tier-cell {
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
  height: 30px;
}

.tick {
  position: absolute;
  top: 0;
  height: 30px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  border-left: 1px solid var(--pms-line-soft);
  box-sizing: border-box;
  font-size: 11px;
  color: var(--pms-muted);
  overflow: hidden;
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

/* ---------------- 网格与行 ---------------- */
.grid-overlay {
  position: absolute;
  z-index: 1;
  pointer-events: none;
}

.grid-line {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 1px;
  background: var(--pms-border);
  opacity: 0.6;
}

.brow {
  position: relative;
  display: flex;
  border-bottom: 1px solid var(--pms-line-soft);
}

.cell {
  position: sticky;
  left: 0;
  z-index: 20;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 3px;
  padding: 0 12px;
  background: var(--pms-surface);
  border-right: 1px solid var(--pms-border);
  box-sizing: border-box;
  overflow: hidden;
  cursor: pointer;
}

.track {
  position: relative;
  flex: 0 0 auto;
  background-color: transparent;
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

.track.no-grid::before {
  display: none;
}

.brow:hover .cell {
  background: var(--pms-surface-2);
}

.brow:hover .track {
  background-color: var(--pms-fill-soft);
}

.brow.selected .cell {
  background: var(--pms-primary-soft);
  box-shadow: inset 3px 0 0 var(--pms-primary);
}

.brow.selected .track {
  background-color: var(--pms-primary-soft);
}

/* 可见性分组行（公开 / 私人） */
.brow-visibility .cell {
  flex-direction: row;
  align-items: center;
  gap: 6px;
  padding: 0 12px;
  background: var(--pms-fill);
  font-size: 12px;
  font-weight: 600;
  color: var(--pms-text-strong);
  cursor: pointer;
}

.brow-visibility:hover .cell {
  background: var(--pms-border);
}

.brow-visibility .track {
  background-color: var(--pms-fill);
}

.vis-icon {
  font-size: 13px;
  color: var(--pms-muted);
}

/* 目录行 */
.brow-folder .cell {
  flex-direction: row;
  align-items: center;
  gap: 6px;
  padding: 0 12px;
  background: var(--pms-fill-soft);
  font-size: 12px;
  font-weight: 600;
  color: var(--pms-text-secondary);
  cursor: pointer;
}

.brow-folder:hover .cell {
  background: var(--pms-fill);
}

.folder-caret {
  transition: transform 0.15s ease;
}

.folder-caret.collapsed {
  transform: rotate(-90deg);
}

.folder-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.folder-count {
  color: var(--pms-muted-light);
  font-weight: 500;
}

/* 项目行 */
.line {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.line-1 {
  height: 20px;
}

.line-2 {
  height: 18px;
}

.line-3 {
  height: 14px;
  gap: 8px;
}

.caret-btn,
.detail-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border: none;
  background: transparent;
  color: var(--pms-muted);
  cursor: pointer;
  padding: 0;
  font-size: 12px;
  line-height: 1;
}

.caret-btn {
  width: 16px;
  height: 16px;
  flex: 0 0 16px;
}

.caret-btn .el-icon {
  transition: transform 0.15s ease;
}

.caret-btn .el-icon.collapsed {
  transform: rotate(-90deg);
}

.caret-btn:hover,
.detail-btn:hover {
  color: var(--pms-primary);
}

.detail-btn {
  margin-left: auto;
  opacity: 0;
  transition: opacity 0.15s ease;
  white-space: nowrap;
}

.brow:hover .detail-btn,
.brow.selected .detail-btn {
  opacity: 1;
}

.type-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex: 0 0 8px;
}

.project-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--pms-text-strong);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex: 1;
  min-width: 40px;
}

.chip {
  flex: 0 0 auto;
  padding: 0 5px;
  border-radius: 4px;
  font-size: 10px;
  line-height: 16px;
}

.chip-muted {
  color: var(--pms-muted);
  background: var(--pms-fill);
}

.type-label {
  font-size: 11px;
  color: var(--pms-muted);
  white-space: nowrap;
  max-width: 80px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.tag-chip {
  font-size: 10px;
  line-height: 16px;
  padding: 0 5px;
  border-radius: 4px;
  color: var(--pms-primary-strong);
  background: var(--pms-primary-soft);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 72px;
}

.owner {
  margin-left: auto;
  font-size: 11px;
  color: var(--pms-muted);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 90px;
}

.row-progress {
  flex: 1;
  min-width: 40px;
}

.progress-text {
  font-size: 11px;
  color: var(--pms-muted);
  white-space: nowrap;
}

/* 子项目行 */
.brow-subproject .cell {
  flex-direction: row;
  align-items: center;
  gap: 6px;
  padding-left: 34px;
  cursor: default;
}

.brow-subproject.can-edit .cell {
  cursor: pointer;
}

.sub-color {
  width: 8px;
  height: 8px;
  flex: 0 0 8px;
  border-radius: 2px;
  opacity: 0.75;
}

.sub-name {
  flex: 1;
  font-size: 12px;
  color: var(--pms-text);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.sub-dates {
  font-size: 11px;
  color: var(--pms-muted);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
}

.sub-edit {
  font-size: 12px;
  color: var(--pms-muted-light);
  opacity: 0;
  transition: opacity 0.15s ease;
}

.brow:hover .sub-edit {
  opacity: 1;
}

.row-action {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  padding: 0;
  border: none;
  border-radius: 4px;
  background: transparent;
  color: var(--pms-muted);
  cursor: pointer;
  opacity: 0;
  transition: opacity 0.15s ease, background 0.15s ease;
}

.brow:hover .row-action,
.brow.selected .row-action {
  opacity: 1;
}

.row-action:hover {
  background: var(--pms-fill);
  color: var(--pms-primary);
}

/* 节点行 */
.brow-milestone .cell {
  flex-direction: row;
  align-items: center;
  gap: 6px;
  padding-left: 34px;
  cursor: pointer;
}

.ms-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  flex: 0 0 7px;
}

.ms-dot.done {
  opacity: 0.5;
}

.ms-dot.canceled {
  opacity: 0.35;
}

.ms-dot.overdue {
  box-shadow: 0 0 0 2px var(--pms-danger-soft-border);
}

.ms-name {
  flex: 1;
  font-size: 12px;
  color: var(--pms-text);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ms-name.done {
  color: var(--pms-muted);
}

.ms-name.canceled {
  color: var(--pms-muted-light);
  text-decoration: line-through;
}

.ms-owner {
  font-size: 11px;
  color: var(--pms-muted-light);
  max-width: 72px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ms-date {
  font-size: 11px;
  color: var(--pms-muted);
  font-variant-numeric: tabular-nums;
}

.ms-date.overdue {
  color: var(--pms-danger);
  font-weight: 600;
}

.brow-loading .cell {
  flex-direction: row;
  align-items: center;
  padding-left: 34px;
  cursor: default;
}

.loading-text {
  font-size: 12px;
  color: var(--pms-muted-light);
}

.brow-more .cell {
  flex-direction: row;
  align-items: center;
  justify-content: center;
  cursor: default;
}

.brow-milestone.ms-selected .cell {
  background: var(--pms-primary-soft);
  box-shadow: inset 3px 0 0 var(--pms-primary);
}

/* 轨道内容 */
.bar {
  position: absolute;
  top: 18px;
  height: 10px;
  border-radius: 5px;
  z-index: 2;
  cursor: pointer;
}

.bar.continues-left {
  border-top-left-radius: 0;
  border-bottom-left-radius: 0;
}

.bar.continues-right {
  border-top-right-radius: 0;
  border-bottom-right-radius: 0;
}

.bar.done {
  opacity: 0.55;
}

.bar.terminated {
  opacity: 0.4;
}

.bar-fill {
  position: absolute;
  top: 18px;
  height: 10px;
  border-radius: 5px;
  z-index: 3;
  pointer-events: none;
}

.bar-tail {
  position: absolute;
  top: 18px;
  height: 10px;
  border-radius: 0 5px 5px 0;
  background-image: repeating-linear-gradient(
    45deg,
    var(--pms-danger) 0,
    var(--pms-danger) 3px,
    transparent 3px,
    transparent 6px
  );
  z-index: 4;
  pointer-events: none;
}

.ms-marker-dot {
  position: absolute;
  width: 9px;
  height: 9px;
  margin-left: -4.5px;
  border-radius: 50%;
  box-shadow: 0 0 0 2px var(--pms-surface);
  border: none;
  padding: 0;
  z-index: 5;
  cursor: pointer;
}

.ms-marker-dot.done {
  opacity: 0.5;
}

.ms-marker-dot.overdue {
  box-shadow: 0 0 0 2px var(--pms-danger);
}

.sub-bar {
  position: absolute;
  top: 13px;
  height: 8px;
  border-radius: 4px;
  z-index: 2;
  opacity: 0.72;
  cursor: pointer;
}

.sub-bar.continues-left {
  border-top-left-radius: 0;
  border-bottom-left-radius: 0;
}

.sub-bar.continues-right {
  border-top-right-radius: 0;
  border-bottom-right-radius: 0;
}

.ms-diamond {
  position: absolute;
  top: 50%;
  width: 10px;
  height: 10px;
  margin-top: -5px;
  margin-left: -5px;
  transform: rotate(45deg);
  border-radius: 2px;
  z-index: 5;
  box-shadow: 0 0 0 2px var(--pms-surface);
}

.ms-diamond.done {
  opacity: 0.5;
}

.ms-diamond.canceled {
  opacity: 0.35;
}

.ms-diamond.overdue {
  box-shadow: 0 0 0 2px var(--pms-danger);
}

.today-line {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 1px;
  background: var(--pms-danger);
  opacity: 0.65;
  z-index: 6;
  pointer-events: none;
}

.board-empty {
  position: sticky;
  left: 0;
  width: 100%;
  padding-top: 48px;
  padding-bottom: 48px;
  box-sizing: border-box;
}

/* 悬浮卡片 */
.hover-card {
  position: fixed;
  z-index: 3000;
  width: 280px;
  padding: 10px 12px;
  border: 1px solid var(--pms-border);
  border-radius: 8px;
  background: var(--pms-surface);
  box-shadow: 0 8px 24px var(--pms-shadow);
  pointer-events: none;
}

.hc-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--pms-text-strong);
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.hc-line {
  font-size: 12px;
  line-height: 18px;
  color: var(--pms-muted);
}

@media (max-width: 1200px) {
  .toolbar-meta {
    display: none;
  }

  .zoom-slider {
    width: 96px;
  }
}
</style>
