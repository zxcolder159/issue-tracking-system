<script setup lang="ts">
import type { DropdownMenuItem } from '@nuxt/ui'
import type { Issue } from '~/types/issue'

const props = defineProps<{
  canEditIssue: (issue: Issue) => boolean
  id: number
  canReorder: boolean
  columnDroppable: boolean
  title: string
  issues: Issue[]
  droppable: boolean
  moving: boolean
}>()

const emit = defineEmits<{
  select: [issue: Issue]
  dragStart: [event: DragEvent, issue: Issue]
  dragEnd: []
  dropIssue: []
  columnDragStart: [event: DragEvent]
  dropColumn: []
  renameStatus: []
  deleteStatus: []
}>()
const hovering = ref(false)

const dropClasses = computed(() => {
  if (hovering.value && (props.droppable || props.columnDroppable)) return 'border-primary bg-primary/20'
  if (props.droppable) return 'border-primary/60 bg-primary/10'
  return 'border-transparent bg-muted'
})
const menuItems: DropdownMenuItem[] = [
  { label: 'Rename', icon: 'i-lucide-pencil', onSelect: () => emit('renameStatus') },
  { label: 'Delete status', icon: 'i-lucide-trash-2', color: 'error', onSelect: () => emit('deleteStatus') },
]

function handleDragOver(event: DragEvent) {
  if (!props.droppable && !props.columnDroppable) return
  event.preventDefault()
  if (event.dataTransfer) event.dataTransfer.dropEffect = 'move'
  hovering.value = true
}

function handleDragLeave(event: DragEvent) {
  if (event.currentTarget instanceof HTMLElement && event.relatedTarget instanceof Node
    && event.currentTarget.contains(event.relatedTarget)) return
  hovering.value = false
}

function handleDrop(event: DragEvent) {
  hovering.value = false
  if (!props.droppable && !props.columnDroppable) return
  event.preventDefault()
  if (props.columnDroppable) emit('dropColumn')
  else emit('dropIssue')
}

watch(() => props.droppable || props.columnDroppable, () => { hovering.value = false })
</script>

<template lang="pug">
section(
  class="column flex h-full w-64 shrink-0 flex-col rounded-lg border p-3 transition-colors lg:min-w-56 lg:flex-1"
  :aria-label="title"
  :style="{ viewTransitionName: `column-${id}` }"
  :class="dropClasses"
  @dragover="handleDragOver"
  @dragleave="handleDragLeave"
  @drop="handleDrop"
)
  div(
    class="mb-4 flex shrink-0 items-center justify-between gap-2"
    :draggable="canReorder && !moving"
    :class="{ 'cursor-grab active:cursor-grabbing': canReorder && !moving }"
    :title="canReorder ? 'Drag to reorder columns' : undefined"
    @dragstart.stop="emit('columnDragStart', $event)"
    @dragend.stop="emit('dragEnd')"
  )
    div(class="flex min-w-0 items-center gap-2")
      u-icon(
        v-if="canReorder"
        name="i-lucide-grip-vertical"
        class="shrink-0 text-dimmed"
      )
      h2(class="truncate text-sm font-semibold" :title="title") {{ title }}
      u-badge(
        color="neutral"
        variant="subtle"
        size="sm"
      ) {{ issues.length }}
    u-dropdown-menu(
      v-if="canReorder"
      :items="menuItems"
    )
      u-button(
        icon="i-lucide-ellipsis"
        color="neutral"
        variant="ghost"
        :aria-label="`Actions for ${title}`"
        :disabled="moving"
        draggable="false"
        @dragstart.stop.prevent
        @click.stop
      )
  div(class="min-h-0 flex-1 space-y-3 overflow-y-auto")
    issue-card(
      v-for="issue in issues"
      :key="issue.id"
      :issue="issue"
      :title="canEditIssue(issue) ? undefined : 'You can only move issues you created.'"
      :draggable="!moving && canEditIssue(issue)"
      :disabled="moving"
      @dragstart="emit('dragStart', $event, issue)"
      @dragend="emit('dragEnd')"
      @click="emit('select', issue)"
    )
    p(
      class="py-5 text-center text-xs text-dimmed"
      v-if="!issues.length"
    ) No issues
</template>
