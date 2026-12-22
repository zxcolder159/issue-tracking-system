<script setup lang="ts">
import { issueTypes, priorities } from '~/constants/issue'
import type { Assignee, IssueFilters } from '~/types/issue'

const props = defineProps<{ assignees: Assignee[] }>()
const filters = defineModel<IssueFilters>({ required: true })
const assigneeOptions = computed(() => [
  { label: 'Assignee', value: null },
  { label: 'Unassigned', value: 'unassigned' as const },
  ...props.assignees.map(user => ({ label: user.name, value: user.id })),
])
const priorityOptions = [{ label: 'Priority', value: null }, ...priorities.map(value => ({ label: value, value }))]
const typeOptions = [{ label: 'Type', value: null }, ...issueTypes.map(value => ({ label: value, value }))]
</script>

<template lang="pug">
div(class="grid grid-cols-2 gap-2 min-[380px]:grid-cols-3 sm:flex sm:items-center")
  u-select(
    class="min-w-0 sm:flex-1 sm:max-w-52"
    v-model="filters.assignee"
    :items="assigneeOptions"
    aria-label="Assignee"
  )
  u-select(
    class="min-w-0 sm:w-36"
    v-model="filters.priority"
    :items="priorityOptions"
    aria-label="Priority"
  )
  u-select(
    class="min-w-0 sm:w-32"
    v-model="filters.type"
    :items="typeOptions"
    aria-label="Type"
  )
  u-input(
    class="min-w-0 min-[380px]:col-span-3 w-full sm:ml-auto sm:w-56 lg:w-72"
    v-model="filters.search"
    type="search"
    icon="i-lucide-search"
    placeholder="Search by name..."
    aria-label="Search by name"
  )
</template>
