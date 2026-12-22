<script setup lang="ts">
import { issueTypes, priorities } from '~/constants/issue'
import type { Assignee, Issue, IssuePatch } from '~/types/issue'
import type { Status } from '~/types/workflow'

const open = defineModel<boolean>('open', { required: true })
const props = defineProps<{
  issues: Issue[]
  statuses: Status[]
  assignees: Assignee[]
  pending: boolean
  error: string
}>()
const emit = defineEmits<{ apply: [patch: IssuePatch] }>()
const { form, initial, patch, invalidDates } = useBulkEdit(toRef(props, 'issues'))
const assigneeOptions = computed(() => [{ id: null, name: 'Unassigned' }, ...props.assignees])
const typeOptions = [...issueTypes]
const priorityOptions = [...priorities]
</script>

<template lang="pug">
u-modal(
  v-model:open="open"
  :title="`Edit issues (${issues.length})`"
  description="Only changed fields will be applied."
  :dismissible="!pending"
  :close="!pending"
  :ui="{ footer: 'justify-end' }"
)
  template(#body)
    fieldset(class="grid gap-4 sm:grid-cols-2" :disabled="pending")
      u-form-field(label="Status")
        u-select(
          class="w-full"
          v-model="form.targetStatusId"
          :items="statuses"
          value-key="id"
          label-key="name"
          placeholder="Mixed values"
        )
      u-form-field(label="Assignee")
        u-select(
          class="w-full"
          v-model="form.assigneeUserId"
          :items="assigneeOptions"
          value-key="id"
          label-key="name"
          placeholder="Mixed values"
        )
      u-form-field(label="Type")
        u-select(
          class="w-full"
          v-model="form.type"
          :items="typeOptions"
          placeholder="Mixed values"
        )
      u-form-field(label="Priority")
        u-select(
          class="w-full"
          v-model="form.priority"
          :items="priorityOptions"
          placeholder="Mixed values"
        )
      u-form-field(
        label="Start date"
        :hint="!form.startDate && !initial.startDate ? 'Mixed values' : undefined"
      )
        u-input(class="w-full" v-model="form.startDate" type="date")
      u-form-field(
        label="Due date"
        :hint="!form.dueDate && !initial.dueDate ? 'Mixed values' : undefined"
      )
        u-input(class="w-full" v-model="form.dueDate" type="date")
    p(
      v-if="invalidDates"
      class="mt-4 text-sm text-error"
    ) Due date precedes start date for at least one issue.
    p(
      v-if="patch.targetStatusId"
      class="mt-4 text-sm text-muted"
    ) Issues that cannot move to this status will be skipped entirely.
    u-alert(
      v-if="error"
      class="mt-4"
      color="error"
      :title="error"
    )
  template(#footer)
    u-button(
      color="neutral"
      variant="outline"
      :disabled="pending"
      @click="open = false"
    ) Cancel
    u-button(
      :loading="pending"
      :disabled="invalidDates || !Object.keys(patch).length"
      @click="emit('apply', patch)"
    ) Apply
</template>
