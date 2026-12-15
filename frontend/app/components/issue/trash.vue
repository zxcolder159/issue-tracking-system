<script setup lang="ts">
import type { TrashedIssue } from '~/types/issue'
import type { Status } from '~/types/workflow'

const props = defineProps<{
  issues: TrashedIssue[]
  statuses: Status[]
  restore: (id: number, targetStatusId?: number) => Promise<void>
}>()
const emit = defineEmits<{ refresh: [] }>()
const { execute, error, pending } = useAction()
const selected = ref<TrashedIssue>()
const targetStatusId = ref<number>()
const open = ref(false)

function handleRestore(issue: TrashedIssue) {
  selected.value = issue
  targetStatusId.value = undefined
  error.value = ''
  if (props.statuses.some(status => status.id === issue.status.id)) return handleConfirm()
  open.value = true
}

async function handleConfirm() {
  const issue = selected.value
  if (!issue) return
  if (await execute(() => props.restore(issue.id, targetStatusId.value))) open.value = false
}
</script>

<template lang="pug">
u-alert(
  v-if="error && !open"
  :title="error"
  color="error"
  :actions="[{ label: 'Refresh', onClick: () => emit('refresh') }]"
)
div(class="min-h-0 overflow-auto rounded-lg border border-default")
  table(class="issue-table")
    thead
      tr
        th Name
        th Status
        th Moved to trash
        th Days left
        th
          span(class="sr-only") Actions
    tbody
      tr(v-for="issue in issues" :key="issue.id")
        td(class="max-w-sm truncate font-medium" :title="issue.title") {{ issue.title }}
        td {{ issue.status.name }}
        td {{ formatIssueDate(issue.deletedAt) }}
        td {{ trashDaysLeft(issue.deletedAt) }}
        td(class="text-right")
          u-button(
            variant="outline"
            icon="i-lucide-undo-2"
            :disabled="pending"
            :loading="pending && selected?.id === issue.id && !open"
            @click="handleRestore(issue)"
          ) Restore
u-modal(
  v-model:open="open"
  title="Restore issue"
  :description="`The original status “${selected?.status.name}” was deleted. Choose a new status for “${selected?.title}”.`"
  :dismissible="!pending"
  :close="!pending"
  :ui="{ footer: 'justify-end' }"
)
  template(#body)
    u-select(
      class="w-full"
      v-model="targetStatusId"
      :items="statuses"
      value-key="id"
      label-key="name"
      placeholder="Select status"
      aria-label="New status"
    )
    u-alert(v-if="error" class="mt-4" :title="error" color="error")
  template(#footer)
    u-button(color="neutral" variant="outline" :disabled="pending" @click="open = false") Cancel
    u-button(:loading="pending" :disabled="!targetStatusId" @click="handleConfirm") Restore
</template>
