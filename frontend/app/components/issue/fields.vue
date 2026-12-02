<script setup lang="ts">
import type { CreateIssueForm } from '~/types/issue'
import type { Member } from '~/types/project'
import { issueTypes, priorities } from '~/constants/issue'

const form = defineModel<CreateIssueForm>({ required: true })
const props = defineProps<{ members: Member[] }>()
const typeOptions = [...issueTypes]
const priorityOptions = [...priorities]
const assigneeOptions = computed(() => [
  { label: 'Unassigned', value: 0 },
  ...props.members.map(member => ({ label: member.name, value: member.id })),
])
const assigneeValue = computed({
  get: () => form.value.assigneeUserId ?? 0,
  set: (value: number) => { form.value.assigneeUserId = value || null },
})
</script>

<template lang="pug">
div(class="space-y-6")
  u-form-field(
    label="Title"
    name="title"
    required
  )
    u-input#title(
      class="w-full"
      v-model="form.title"
      autofocus
      placeholder="Issue title"
    )
  div(class="grid gap-6 md:grid-cols-[minmax(0,1fr)_240px]")
    u-form-field(
      label="Description"
      name="description"
    )
      u-textarea#description(
        class="w-full"
        v-model="form.description"
        :rows="14"
        placeholder="Add a description…"
        :ui="{ base: 'resize-y' }"
      )
    div(class="space-y-4")
      u-form-field(
        label="Assignee"
        name="assigneeUserId"
      )
        u-select#assignee(
          class="w-full"
          v-model="assigneeValue"
          :items="assigneeOptions"
        )
      u-form-field(
        label="Type"
        name="type"
        required
      )
        u-select#type(
          class="w-full"
          v-model="form.type"
          :items="typeOptions"
          placeholder="Select type"
        )
      u-form-field(
        label="Priority"
        name="priority"
        required
      )
        u-select#priority(
          class="w-full"
          v-model="form.priority"
          :items="priorityOptions"
          placeholder="Select priority"
        )
      u-form-field(
        label="Start date"
        name="startDate"
        required
      )
        u-input#start(
          class="w-full"
          v-model="form.startDate"
          type="date"
        )
      u-form-field(
        label="Due date"
        name="dueDate"
        required
      )
        u-input#due(
          class="w-full"
          v-model="form.dueDate"
          type="date"
          :min="form.startDate || undefined"
        )
</template>
