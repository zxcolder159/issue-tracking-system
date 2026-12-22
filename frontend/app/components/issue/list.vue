<script setup lang="ts">
import type { BadgeProps, TableColumn, TableRow } from '@nuxt/ui'
import type { Status } from '~/types/workflow'
import type { Assignee, Issue, IssuePatch } from '~/types/issue'

const props = defineProps<{
  issues: Issue[]
  canEditIssue: (issue: Issue) => boolean
  statuses: Status[]
  assignees: Assignee[]
  bulkUpdate: (ids: number[], patch: IssuePatch) => Promise<number[]>
  bulkRemove: (ids: number[]) => Promise<void>
}>()
const emit = defineEmits<{ select: [issue: Issue] }>()

const rowSelection = ref<Record<string, boolean>>({})
const getRowId = (issue: Issue) => String(issue.id)
const rowSelectionOptions = {
  enableRowSelection: (row: TableRow<Issue>) => props.canEditIssue(row.original),
}
const editable = computed(() => props.issues.filter(props.canEditIssue))
const selected = computed(() => editable.value.filter(issue => rowSelection.value[issue.id]))
const editOpen = ref(false)
const deleteOpen = ref(false)
const { pending, error, execute } = useAction()
const toast = useToast()

function selectIssues(ids: number[]) {
  rowSelection.value = Object.fromEntries(ids.map(id => [id, true]))
}

watch(editable, () => {
  if (!selected.value.length) {
    editOpen.value = false
    deleteOpen.value = false
  }
  if (selected.value.length !== Object.keys(rowSelection.value).length) {
    selectIssues(selected.value.map(issue => issue.id))
  }
})

function handleEdit() {
  error.value = ''
  editOpen.value = true
}

async function handleApply(patch: IssuePatch) {
  const ids = selected.value.map(issue => issue.id)
  await execute(async () => {
    const skipped = await props.bulkUpdate(ids, patch)
    selectIssues(skipped)
    editOpen.value = false
    toast.add({
      title: `Issues updated: ${ids.length - skipped.length}`,
      description: skipped.length ? `Transition unavailable for ${skipped.length} issues. They remain selected.` : undefined,
      color: skipped.length ? 'warning' : 'success',
    })
  })
}

async function moveToTrash() {
  const ids = selected.value.map(issue => issue.id)
  await props.bulkRemove(ids)
  rowSelection.value = {}
  toast.add({ title: `Moved to trash: ${ids.length}`, color: 'success' })
}

const columns: TableColumn<Issue>[] = [
  { id: 'selection' },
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
div(v-if="selected.length" class="flex flex-wrap items-center gap-2")
  span(class="mr-2 text-sm font-medium") Selected: {{ selected.length }}
  u-button(size="sm" @click="handleEdit") Edit…
  u-button(
    size="sm"
    color="error"
    variant="soft"
    @click="deleteOpen = true"
  ) Move to trash
  u-button(
    size="sm"
    color="neutral"
    variant="ghost"
    @click="rowSelection = {}"
  ) Clear selection
u-table(
  v-model:row-selection="rowSelection"
  :get-row-id="getRowId"
  :row-selection-options="rowSelectionOptions"
  :data="issues"
  :columns="columns"
  caption="Issues"
  sticky
  @select="handleSelect"
)
  template(#selection-header="{ table }")
    u-checkbox(
      v-if="editable.length"
      aria-label="Select all editable issues"
      :model-value="table.getIsAllRowsSelected() || (table.getIsSomeRowsSelected() ? 'indeterminate' : false)"
      @update:model-value="table.toggleAllRowsSelected(!!$event)"
    )
  template(#selection-cell="{ row }")
    u-checkbox(
      v-if="row.getCanSelect()"
      :model-value="row.getIsSelected()"
      @update:model-value="row.toggleSelected(!!$event)"
      :aria-label="`Select ${row.original.title}`"
      @click.stop
      @keydown.stop
    )
  template(#title-cell="{ row }")
    span(
      class="block max-w-[50vw] truncate font-medium text-highlighted sm:max-w-sm"
      :title="row.original.title"
    ) {{ row.original.title }}
  template(#status-cell="{ row }")
    span(
      class="block max-w-48 truncate"
      :title="row.original.status"
    ) {{ row.original.status }}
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
issue-bulk-edit-modal(
  v-if="editOpen"
  v-model:open="editOpen"
  :issues="selected"
  :statuses="statuses"
  :assignees="assignees"
  :pending="pending"
  :error="error"
  @apply="handleApply"
)
common-confirm-modal(
  v-model:open="deleteOpen"
  :title="`Move selected issues to trash (${selected.length})?`"
  description="These issues will disappear from the board."
  confirm-label="Move to trash"
  :action="moveToTrash"
)
</template>
