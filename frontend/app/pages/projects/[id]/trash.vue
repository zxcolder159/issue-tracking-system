<script setup lang="ts">
import { trashRetentionDays } from '~/constants/issue'

const { projectId } = defineProps<{ projectId: number }>()
useHead({ title: 'Trash · Issue Tracker' })
const { issues, statuses, search, restore, initialLoading, error, refresh } = useTrash(projectId)
</script>

<template lang="pug">
div(class="flex min-h-0 flex-1 flex-col gap-4 p-4 sm:p-6")
  div(class="flex items-center gap-4")
    u-button(
      :to="`/projects/${projectId}`"
      icon="i-lucide-arrow-left"
      color="neutral"
      variant="link"
    ) Back to board
    h1(class="text-xl font-semibold") Trash
  p(class="text-sm text-muted") Retention period is {{ trashRetentionDays }} days.
  u-input(
    class="w-full sm:w-72"
    v-model="search"
    type="search"
    placeholder="Search by name..."
    icon="i-lucide-search"
    aria-label="Search by name"
  )
  u-alert(
    v-if="error"
    :title="getApiErrorMessage(error)"
    color="error"
    :actions="[{ label: 'Retry', onClick: () => refresh() }]"
  )
  u-skeleton(v-else-if="initialLoading" class="h-48")
  p(v-else-if="!issues.length" class="py-12 text-center text-sm text-muted")
    | {{ search.trim() ? 'No matching issues.' : 'Trash is empty.' }}
  issue-trash(
    v-else
    :issues="issues"
    :statuses="statuses"
    :restore="restore"
    @refresh="refresh()"
  )
</template>
