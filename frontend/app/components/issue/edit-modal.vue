<script setup lang="ts">
import type { CreateIssueInput, Issue } from '~/types/issue'
import type { Member } from '~/types/project'
import { createIssueFormSchema } from '~/schemas/issue'
import type { Form, FormSubmitEvent } from '@nuxt/ui'
import type { ShallowUnwrapRef } from 'vue'

const open = defineModel<boolean>('open', { required: true })
const props = defineProps<{
  issue: Issue
  members: Member[]
  update: (id: number, input: CreateIssueInput) => Promise<void>
  remove: (id: number) => Promise<void>
}>()
const issueForm = useTemplateRef<ShallowUnwrapRef<Form<typeof createIssueFormSchema>>>('issueForm')
const deleting = ref(false)
const pending = ref(false)
const saving = computed(() => pending.value || (issueForm.value?.loading ?? false))
const error = ref('')
const form = ref(toForm(props.issue))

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
  deleting.value = false
  error.value = ''
  form.value = toForm(props.issue)
  issueForm.value?.clear()
})

async function run(action: () => Promise<void>) {
  pending.value = true
  error.value = ''
  try {
    await action()
  } catch {
    error.value = 'Could not save changes. Please try again.'
  } finally {
    pending.value = false
  }
}

async function handleSubmit(event: FormSubmitEvent<CreateIssueInput>) {
  await run(async () => {
    await props.update(props.issue.id, {
      ...event.data,
      startDate: new Date(`${event.data.startDate}T00:00:00`).toISOString(),
      dueDate: new Date(`${event.data.dueDate}T00:00:00`).toISOString(),
    })
    open.value = false
  })
}

async function handleDelete() {
  await run(async () => {
    await props.remove(props.issue.id)
    open.value = false
  })
}

</script>

<template lang="pug">
u-modal(
  v-model:open="open"
  :title="`Edit issue #${issue.id}`"
  description="Update issue details."
  :dismissible="!saving"
  :close="!saving"
  :ui="{ content: 'sm:max-w-3xl', footer: 'justify-end' }"
)
  template(#body)
    div(class="space-y-6")
      u-alert(
        v-if="error"
        :title="error"
        color="error"
        role="alert"
      )
      p(v-if="deleting") Move this issue to trash? It will disappear from the board.
      u-form(
        v-show="!deleting"
        ref="issueForm"
        :state="form"
        :schema="createIssueFormSchema"
        @submit="handleSubmit"
      )
        issue-fields(
          v-model="form"
          :members="members"
        )
  template(#footer)
    template(v-if="deleting")
      u-button(
        color="neutral"
        variant="outline"
        :disabled="saving"
        @click="deleting = false"
      ) Cancel
      u-button(
        color="error"
        :loading="saving"
        @click="handleDelete"
      ) Move to trash
    template(v-else)
      u-button(
        class="mr-auto"
        color="error"
        variant="ghost"
        :disabled="saving"
        @click="deleting = true"
      ) Delete
      u-button(
        color="neutral"
        variant="outline"
        :disabled="saving"
        @click="open = false"
      ) Cancel
      u-button(
        @click="issueForm?.submit()"
        :loading="saving"
      ) Save changes
</template>
