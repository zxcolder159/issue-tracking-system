<script setup lang="ts">
import type { TableColumn } from '@nuxt/ui'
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

const columns: TableColumn<TrashedIssue>[] = [
  { accessorKey: 'title', header: 'Name' },
  { accessorKey: 'status', header: 'Status' },
  { id: 'deleted', header: 'Moved to trash', accessorFn: issue => formatIssueDate(issue.deletedAt) },
  { id: 'remaining', header: 'Days left', accessorFn: issue => trashDaysLeft(issue.deletedAt) },
  { id: 'actions', meta: { class: { td: 'text-right' } } },
]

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
u-table(
  :data="issues"
  :columns="columns"
  caption="Deleted issues"
  sticky
)
  template(#title-cell="{ row }")
    span(class="block max-w-[50vw] truncate font-medium text-highlighted sm:max-w-sm" :title="row.original.title") {{ row.original.title }}
  template(#status-cell="{ row }")
    span(class="block max-w-48 truncate" :title="row.original.status.name") {{ row.original.status.name }}
  template(#actions-header)
    span(class="sr-only") Actions
  template(#actions-cell="{ row }")
    u-button(
      variant="outline"
      icon="i-lucide-undo-2"
      :disabled="pending"
      :loading="pending && selected?.id === row.original.id && !open"
      @click="handleRestore(row.original)"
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
