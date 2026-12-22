<script setup lang="ts">
import type { Issue } from '~/types/issue'
import type { Status } from '~/types/workflow'

const props = defineProps<{
  projectId: number
  canManage: boolean
  canCreate: boolean
  canEditIssue: (issue: Issue) => boolean
}>()
const {
  issues, assignees, statuses, initialLoading, error, disconnected, refresh,
  create, update, changeStatus, remove, bulkUpdate, bulkRemove, allowedStatuses, reorderStatuses,
} = useIssues(() => props.projectId)
const { filters, filteredIssues } = useIssueFilters(issues)
const views = [
  { label: 'Board', icon: 'i-lucide-columns-3' },
  { label: 'List', icon: 'i-lucide-list' },
  { label: 'Gantt', icon: 'i-lucide-chart-gantt' },
]
const view = ref('Board')
const createStatusOpen = ref(false)
const renameStatusOpen = ref(false)
const deleteStatusOpen = ref(false)
const selectedStatus = ref<Status>()
const createOpen = ref(false)
const editOpen = ref(false)
const selectedId = ref<number>()
const selectedIssue = computed(() => issues.value.find(issue => issue.id === selectedId.value))

function handleRenameStatus(status: Status) {
  selectedStatus.value = status
  renameStatusOpen.value = true
}

function handleDeleteStatus(status: Status) {
  selectedStatus.value = status
  deleteStatusOpen.value = true
}

function handleSelect(issue: Issue) {
  selectedId.value = issue.id
  editOpen.value = true
}

function handleWorkflowChange() {
  if (disconnected.value) refresh()
}
</script>

<template lang="pug">
div(class="flex min-h-0 min-w-0 flex-1 flex-col gap-4")
  issue-filters(
    v-model="filters"
    :assignees="assignees"
  )
  div(class="flex shrink-0 flex-wrap items-center justify-between gap-2")
    u-field-group(aria-label="Issue view")
      u-button(
        v-for="item in views"
        :key="item.label"
        :icon="item.icon"
        :ui="{ leadingIcon: 'hidden sm:block' }"
        :aria-pressed="view === item.label"
        :variant="view === item.label ? 'soft' : 'outline'"
        :color="view === item.label ? 'primary' : 'neutral'"
        @click="view = item.label"
      ) {{ item.label }}
    u-button(
      v-if="canCreate"
      icon="i-lucide-plus"
      :disabled="initialLoading || !!error"
      @click="createOpen = true"
    ) Create issue
  u-alert(
    v-if="disconnected && !error"
    title="Automatic updates interrupted"
    color="warning"
  )
  u-alert(
    v-if="error"
    :title="getApiErrorMessage(error)"
    color="error"
    variant="subtle"
    :actions="[{ label: 'Retry', onClick: () => refresh() }]"
  )
  issue-board(
    v-else-if="view === 'Board'"
    :issues="filteredIssues"
    :statuses="statuses"
    :loading="initialLoading"
    :can-reorder="canManage"
    :reorder-statuses="reorderStatuses"
    :can-edit-issue="canEditIssue"
    :allowed-statuses="allowedStatuses"
    :change-status="changeStatus"
    @select="handleSelect"
    @add-status="createStatusOpen = true"
    @rename-status="handleRenameStatus"
    @delete-status="handleDeleteStatus"
  )
  u-skeleton(v-else-if="initialLoading" class="h-48")
  p(v-else-if="!filteredIssues.length" class="py-12 text-center text-sm text-muted")
    | {{ issues.length ? 'No matching issues.' : 'No issues yet.' }}
  issue-list(
    v-else-if="view === 'List'"
    :issues="filteredIssues"
    :can-edit-issue="canEditIssue"
    :assignees="assignees"
    :statuses="statuses"
    :bulk-update="bulkUpdate"
    :bulk-remove="bulkRemove"
    @select="handleSelect"
  )
  issue-gantt(
    v-else
    :issues="filteredIssues"
    @select="handleSelect"
  )
  issue-create-modal(
    v-if="canCreate"
    v-model:open="createOpen"
    :create="create"
    :project-id="props.projectId"
    :assignees="assignees"
  )
  issue-edit-modal(
    v-if="selectedIssue"
    v-model:open="editOpen"
    :issue="selectedIssue"
    :can-edit="canEditIssue(selectedIssue)"
    :assignees="assignees"
    :update="update"
    :remove="remove"
  )
  workflow-create-modal(
    v-if="canManage"
    v-model:open="createStatusOpen"
    :project-id="projectId"
    :statuses="statuses"
    @created="handleWorkflowChange"
  )
  template(v-if="canManage && selectedStatus")
    workflow-rename-modal(
      v-model:open="renameStatusOpen"
      :project-id="projectId"
      :status="selectedStatus"
      @renamed="handleWorkflowChange"
    )
    workflow-delete-modal(
      v-if="deleteStatusOpen"
      v-model:open="deleteStatusOpen"
      :project-id="projectId"
      :status="selectedStatus"
      :statuses="statuses"
      @deleted="handleWorkflowChange"
    )
</template>
