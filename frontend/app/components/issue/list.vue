<script setup lang="ts">
import type { BadgeProps, TableColumn, TableRow } from '@nuxt/ui'
import type { Issue } from '~/types/issue'

defineProps<{ issues: Issue[] }>()
const emit = defineEmits<{ select: [issue: Issue] }>()

const columns: TableColumn<Issue>[] = [
  { accessorKey: 'title', header: 'Name' },
  { accessorKey: 'status', header: 'Status' },
  { accessorKey: 'assigneeName', header: 'Assignee' },
  { accessorKey: 'priority', header: 'Priority' },
  { accessorKey: 'type', header: 'Type' },
  { id: 'start', header: 'Start', accessorFn: issue => formatIssueDate(issue.startDate) },
  { id: 'due', header: 'Due', accessorFn: issue => formatIssueDate(issue.dueDate) },
]
const priorityColors: Record<string, BadgeProps['color']> = {
  Critical: 'error',
  High: 'warning',
}

function handleSelect(_event: Event, row: TableRow<Issue>) {
  emit('select', row.original)
}
</script>

<template lang="pug">
u-table(
  :data="issues"
  :columns="columns"
  caption="Issues"
  sticky
  @select="handleSelect"
)
  template(#title-cell="{ row }")
    span(class="block max-w-[50vw] truncate font-medium text-highlighted sm:max-w-sm" :title="row.original.title") {{ row.original.title }}
  template(#status-cell="{ row }")
    span(class="block max-w-48 truncate" :title="row.original.status") {{ row.original.status }}
  template(#assigneeName-cell="{ row }")
    div(class="flex items-center gap-2")
      u-avatar(
        v-if="row.original.assigneeName"
        :alt="row.original.assigneeName"
        size="2xs"
      )
      u-icon(v-else name="i-lucide-user-round" class="size-4 text-dimmed")
      | {{ row.original.assigneeName ?? 'Unassigned' }}
  template(#priority-cell="{ row }")
    u-badge(
      :color="priorityColors[row.original.priority] ?? 'neutral'"
      variant="soft"
    ) {{ row.original.priority }}
</template>
