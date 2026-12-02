<script setup lang="ts">

import type { Issue } from '~/types/issue'

useHead({ title: 'Board · Issue Tracking System' })
const projectId = Number(useRuntimeConfig().public.projectId)
const { issues, members, statuses, loading, error, refresh, create, update, changeStatus, remove, allowedStatuses } = useIssues(projectId)
const createOpen = ref(false)
const editOpen = ref(false)
const selectedId = ref<number>()
const selectedIssue = computed(() => issues.value.find(issue => issue.id === selectedId.value))

function handleSelect(issue: Issue) {
  selectedId.value = issue.id
  editOpen.value = true
}
</script>

<template lang="pug">
main(class="flex h-dvh min-w-0 flex-col gap-4 p-4 sm:p-6")
  div(class="flex shrink-0 justify-end")
    u-button(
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
    :allowed-statuses="allowedStatuses"
    :change-status="changeStatus"
    @select="handleSelect"
  )
  issue-create-modal(
    v-model:open="createOpen"
    :create="create"
    :project-id="projectId"
    :members="members"
  )
  issue-edit-modal(
    v-if="selectedIssue"
    v-model:open="editOpen"
    :issue="selectedIssue"
    :members="members"
    :update="update"
    :remove="remove"
  )
</template>
