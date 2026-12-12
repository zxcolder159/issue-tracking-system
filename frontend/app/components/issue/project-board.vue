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
  issues, assignees, statuses, loading, error, refresh,
  create, update, changeStatus, remove, allowedStatuses, reorderStatuses,
} = useIssues(() => props.projectId)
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
</script>

<template lang="pug">
div(class="flex min-h-0 min-w-0 flex-1 flex-col gap-4")
  div(class="flex shrink-0 items-center justify-between gap-3")
    h1(class="text-lg font-semibold") Board
    u-button(
      v-if="canCreate"
      icon="i-lucide-plus"
      :disabled="loading || !!error"
      @click="createOpen = true"
    ) Create issue
  u-alert(
    v-if="error"
    :title="error"
    color="error"
    variant="subtle"
    :actions="[{ label: 'Retry', onClick: () => refresh() }]"
  )
  issue-board(
    :issues="issues"
    :statuses="statuses"
    :loading="loading"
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
    :change-status="changeStatus"
  )
  workflow-create-modal(
    v-if="canManage"
    v-model:open="createStatusOpen"
    :project-id="projectId"
    :statuses="statuses"
    @created="refresh()"
  )
  template(v-if="canManage && selectedStatus")
    workflow-rename-modal(
      v-model:open="renameStatusOpen"
      :project-id="projectId"
      :status="selectedStatus"
      @renamed="refresh()"
    )
    workflow-delete-modal(
      v-model:open="deleteStatusOpen"
      :project-id="projectId"
      :status="selectedStatus"
      :statuses="statuses"
      @deleted="refresh()"
    )
</template>
