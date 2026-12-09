<script setup lang="ts">
import type { Assignee, CreateIssueInput, Issue } from '~/types/issue'
import { createIssueFormSchema } from '~/schemas/issue'
import { statusSchema } from '~/schemas/project'
import type { Form, FormSubmitEvent } from '@nuxt/ui'
import type { ShallowUnwrapRef } from 'vue'

const open = defineModel<boolean>('open', { required: true })
const props = defineProps<{
  canEdit: boolean
  issue: Issue
  assignees: Assignee[]
  update: (id: number, input: CreateIssueInput) => Promise<void>
  remove: (id: number) => Promise<void>
  changeStatus: (id: number, statusId: number) => Promise<void>
}>()
const issueForm = useTemplateRef<ShallowUnwrapRef<Form<typeof createIssueFormSchema>>>('issueForm')
const deleteConfirmationOpen = ref(false)
const { pending, error, execute } = useAction()
const saving = computed(() => pending.value || (issueForm.value?.loading ?? false))
const form = ref(toForm(props.issue))
const selectedStatusId = ref(props.issue.statusId)
const { $api } = useNuxtApp()
const { data: availableStatuses, status: statusesRequestStatus, error: statusesError, refresh: refreshStatuses, clear: clearStatuses } = useFetch(
  () => `/issues/${props.issue.id}/statuses`,
  { $fetch: $api, server: false, immediate: false, watch: false, default: () => [], transform: statusSchema.array().parse },
)
watch([open, () => props.issue.id, () => props.canEdit], ([isOpen, , canEdit]) => {
  clearStatuses()
  if (isOpen && canEdit) refreshStatuses()
}, { immediate: true })
const statusOptions = computed(() => [
  { label: props.issue.status, value: props.issue.statusId },
  ...availableStatuses.value.filter(status => status.id !== props.issue.statusId).map(status => ({ label: status.name, value: status.id })),
])

function toForm(issue: Issue) {
  const date = (value: string) => {
    const local = new Date(value)
    return `${local.getFullYear()}-${String(local.getMonth() + 1).padStart(2, '0')}-${String(local.getDate()).padStart(2, '0')}`
  }
  return {
    projectId: issue.projectId,
    title: issue.title,
    description: issue.description,
    type: createIssueFormSchema.shape.type.safeParse(issue.type).data,
    priority: createIssueFormSchema.shape.priority.safeParse(issue.priority).data,
    assigneeUserId: issue.assigneeUserId,
    startDate: date(issue.startDate),
    dueDate: date(issue.dueDate),
  }
}

watch(open, () => {
  deleteConfirmationOpen.value = false
  error.value = ''
  form.value = toForm(props.issue)
  selectedStatusId.value = props.issue.statusId
  issueForm.value?.clear()
})

async function handleSubmit(event: FormSubmitEvent<CreateIssueInput>) {
  let detailsSaved = false
  const saved = await execute(async () => {
    await props.update(props.issue.id, toIssueInput(event.data))
    detailsSaved = true
    if (selectedStatusId.value !== props.issue.statusId) {
      await props.changeStatus(props.issue.id, selectedStatusId.value)
    }
    open.value = false
  })
  if (!saved && detailsSaved) {
    error.value = `Issue details were saved, but the status was not changed. ${error.value}`
  }
}

async function handleDelete() {
  await execute(async () => {
    await props.remove(props.issue.id)
    open.value = false
  })
}
</script>

<template lang="pug">
u-modal(
  v-model:open="open"
  :title="`${canEdit ? 'Edit issue' : 'Issue'} #${issue.id}`"
  :description="canEdit ? 'Update issue details.' : 'Issue details.'"
  :dismissible="!saving"
  :close="!saving"
  :ui="{ content: 'sm:max-w-5xl', footer: 'justify-end' }"
)
  template(#body)
    div(class="space-y-6")
      u-alert(
        v-if="error"
        :title="error"
        color="error"
        role="alert"
      )
      p(v-if="deleteConfirmationOpen") Move this issue to trash? It will disappear from the board.
      u-form(
        v-show="!deleteConfirmationOpen"
        ref="issueForm"
        :disabled="!canEdit"
        :state="form"
        :schema="createIssueFormSchema"
        @submit="handleSubmit"
      )
        issue-fields(
          v-model="form"
          :assignees="assignees"
        )
          template(#status)
            u-form-field(label="Status")
              u-select(
                class="w-full"
                v-model="selectedStatusId"
                :items="statusOptions"
                :loading="statusesRequestStatus === 'pending'"
                :disabled="!canEdit || statusesRequestStatus === 'pending' || !!statusesError"
              )
              p(v-if="statusesError" class="mt-1 text-sm text-error" role="alert") {{ getApiErrorMessage(statusesError) }}
  template(#footer)
    template(v-if="deleteConfirmationOpen")
      u-button(
        color="neutral"
        variant="outline"
        :disabled="saving"
        @click="deleteConfirmationOpen = false"
      ) Cancel
      u-button(
        color="error"
        :loading="saving"
        @click="handleDelete"
      ) Move to trash
    template(v-else)
      u-button(
        v-if="canEdit"
        class="mr-auto"
        color="error"
        variant="ghost"
        :disabled="saving"
        @click="deleteConfirmationOpen = true"
      ) Move to trash
      u-button(
        color="neutral"
        variant="outline"
        :disabled="saving"
        @click="open = false"
      ) Cancel
      u-button(
        v-if="canEdit"
        @click="issueForm?.submit()"
        :loading="saving"
      ) Save
</template>
