<script setup lang="ts">
import type { Issue } from '~/types/issue'
import type { Status } from '~/types/workflow'

const props = defineProps<{
  canEditIssue: (issue: Issue) => boolean
  issues: Issue[]
  loading: boolean
  statuses: Status[]
  canReorder: boolean
  reorderStatuses: (statusIds: number[]) => Promise<void>
  allowedStatuses: (id: number) => Promise<Status[]>
  changeStatus: (id: number, targetStatusId: number) => Promise<void>
}>()
const draggedIssue = ref<Issue>()
const draggedColumnId = ref<number>()
const pendingColumnOrder = ref<Status[]>()
const dropStatuses = ref<Status[]>([])
const moving = ref(false)
const pendingMove = ref<{ id: number; statusId: number }>()
const moveError = ref('')

async function handleDragStart(event: DragEvent, issue: Issue) {
  if (!event.dataTransfer || moving.value || !props.canEditIssue(issue)) {
    event.preventDefault()
    return
  }
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('text/plain', String(issue.id))
  draggedIssue.value = issue
  dropStatuses.value = []
  moveError.value = ''
  try {
    const statuses = await props.allowedStatuses(issue.id)
    if (draggedIssue.value?.id === issue.id) dropStatuses.value = statuses
  } catch {
    if (draggedIssue.value?.id === issue.id) {
      moveError.value = 'Could not load available statuses. Try dragging the issue again.'
    }
  }
}

function handleDragEnd() {
  draggedIssue.value = undefined
  draggedColumnId.value = undefined
  dropStatuses.value = []
}

async function animateMove(update: () => void) {
  if (!document.startViewTransition || matchMedia('(prefers-reduced-motion: reduce)').matches) {
    update()
    return
  }
  const transition = document.startViewTransition(async () => {
    update()
    await nextTick()
  })
  await transition.updateCallbackDone
}

async function handleDrop(statusId: number) {
  const issue = draggedIssue.value
  const target = dropStatuses.value.find(target => target.id === statusId)
  if (!issue || moving.value || !target) return
  handleDragEnd()
  moving.value = true
  try {
    await animateMove(() => { pendingMove.value = { id: issue.id, statusId } })
    await props.changeStatus(issue.id, target.id)
  } catch {
    await animateMove(() => { pendingMove.value = undefined })
    moveError.value = 'Could not move the issue. Please try again.'
  } finally {
    pendingMove.value = undefined
    moving.value = false
  }
}

function handleColumnDragStart(event: DragEvent, id: number) {
  if (!event.dataTransfer || moving.value || !props.canReorder) {
    event.preventDefault()
    return
  }
  handleDragEnd()
  event.dataTransfer.effectAllowed = 'move'
  event.dataTransfer.setData('text/plain', String(id))
  draggedColumnId.value = id
  moveError.value = ''
}

async function handleColumnDrop(id: number) {
  if (!props.canReorder || moving.value || draggedColumnId.value === undefined || draggedColumnId.value === id) return
  const order = [...props.statuses]
  const from = order.findIndex(status => status.id === draggedColumnId.value)
  const to = order.findIndex(status => status.id === id)
  if (from < 0 || to < 0) return
  const [column] = order.splice(from, 1)
  order.splice(to, 0, column!)
  handleDragEnd()
  moving.value = true
  try {
    await animateMove(() => { pendingColumnOrder.value = order })
    await props.reorderStatuses(order.map(status => status.id))
  } catch {
    await animateMove(() => { pendingColumnOrder.value = undefined })
    moveError.value = 'Could not reorder columns. Please refresh the board and try again.'
  } finally {
    pendingColumnOrder.value = undefined
    moving.value = false
  }
}

const icons: Record<string, string> = {
  'To Do': 'i-lucide-circle-dashed',
  'In Progress': 'i-lucide-circle-dot',
  'In Review': 'i-lucide-circle-ellipsis',
  'Done': 'i-lucide-circle-check',
}
const columns = computed(() => (pendingColumnOrder.value ?? props.statuses).map(status => ({
  id: status.id,
  title: status.name,
  status,
  icon: icons[status.name] ?? 'i-lucide-circle',
  issues: props.issues.filter(issue => (pendingMove.value?.id === issue.id ? pendingMove.value.statusId : issue.statusId) === status.id),
})))
const emit = defineEmits<{ select: [issue: Issue]; addStatus: []; renameStatus: [status: Status]; deleteStatus: [status: Status] }>()
</script>

<template lang="pug">
u-alert(
  v-if="moveError"
  :title="moveError"
  color="error"
  role="alert"
)
div(class="board flex min-h-0 min-w-0 flex-1 gap-4 overflow-x-auto overscroll-x-contain pb-2")
  template(v-if="loading")
    u-skeleton(
      class="h-full w-64 shrink-0"
      v-for="status in [1, 2, 3, 4]"
      :key="status"
      role="status"
      aria-label="Loading issues"
    )
  template(v-else)
    issue-column(
      v-for="column in columns"
      :key="column.id"
      v-bind="column"
      :droppable="dropStatuses.some(target => target.id === column.id)"
      :moving="moving"
      :can-reorder="canReorder"
      :column-droppable="draggedColumnId !== undefined && draggedColumnId !== column.id"
      @column-drag-start="handleColumnDragStart($event, column.id)"
      @drop-column="handleColumnDrop(column.id)"
      :can-edit-issue="canEditIssue"
      @drag-start="handleDragStart"
      @drag-end="handleDragEnd"
      @drop-issue="handleDrop(column.id)"
      @select="emit('select', $event)"
      @rename-status="emit('renameStatus', column.status)"
      @delete-status="emit('deleteStatus', column.status)"
    )
  u-button(
    v-if="canReorder && !loading"
    class="h-12 w-48 shrink-0 justify-center"
    icon="i-lucide-plus"
    color="neutral"
    variant="outline"
    :disabled="moving"
    @click="emit('addStatus')"
  ) Add status
</template>
