<script setup lang="ts">
import type { Issue } from '~/types/issue'

const props = defineProps<{
  canEditIssue: (issue: Issue) => boolean
  title: string
  icon: string
  issues: Issue[]
  droppable: boolean
  moving: boolean
}>()

const emit = defineEmits<{
  select: [issue: Issue]
  dragStart: [event: DragEvent, issue: Issue]
  dragEnd: []
  dropIssue: []
}>()
const hovering = ref(false)

function handleDragOver(event: DragEvent) {
  if (!props.droppable) return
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
  if (!props.droppable) return
  event.preventDefault()
  emit('dropIssue')
}

watch(() => props.droppable, () => { hovering.value = false })
</script>

<template lang="pug">
section(
  class="column flex h-full w-64 shrink-0 flex-col rounded-lg border p-3 transition-colors lg:min-w-0 lg:flex-1"
  :aria-label="title"
  :class="droppable ? (hovering ? 'border-primary bg-primary/20' : 'border-primary/60 bg-primary/10') : 'border-transparent bg-muted'"
  @dragover="handleDragOver"
  @dragleave="handleDragLeave"
  @drop="handleDrop"
)
  div(class="mb-4 flex shrink-0 items-center justify-between gap-2")
    div(class="flex items-center gap-2")
      u-icon(
        class="text-muted"
        :name="icon"
      )
      h2(class="text-sm font-semibold") {{ title }}
      u-badge(
        color="neutral"
        variant="subtle"
        size="sm"
      ) {{ issues.length }}
  div(class="min-h-0 flex-1 space-y-3 overflow-y-auto")
    issue-card(
      v-for="issue in issues"
      :key="issue.id"
      :issue="issue"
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
