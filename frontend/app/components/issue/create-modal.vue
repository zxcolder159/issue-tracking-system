<script setup lang="ts">
import type { Form, FormErrorEvent, FormSubmitEvent } from '@nuxt/ui'
import type { ShallowUnwrapRef } from 'vue'
import type { CreateIssueForm, CreateIssueInput, Issue } from '~/types/issue'
import { createIssueFormSchema } from '~/schemas/issue'
import type { Member } from '~/types/project'

const props = defineProps<{ projectId: number; members: Member[]; create: (input: CreateIssueInput) => Promise<Issue> }>()
const open = defineModel<boolean>('open', { required: true })
const issueForm = useTemplateRef<ShallowUnwrapRef<Form<typeof createIssueFormSchema>>>('issueForm')
const saving = computed(() => issueForm.value?.loading ?? false)
const saveError = ref('')
const emptyForm = (): CreateIssueForm => ({
  projectId: props.projectId,
  title: '',
  description: '',
  type: undefined,
  priority: undefined,
  startDate: '',
  dueDate: '',
  assigneeUserId: null,
})
const form = ref(emptyForm())
watch(open, value => {
  if (!value) return
  form.value = emptyForm()
  saveError.value = ''
  issueForm.value?.clear()
})

function handleError(event: FormErrorEvent) {
  const id = event.errors[0]?.id
  if (!id) return
  watch(saving, () => document.getElementById(id)?.focus(), { once: true, flush: 'post' })
}

async function handleSubmit(event: FormSubmitEvent<CreateIssueInput>) {
  saveError.value = ''
  try {
    await props.create({
      ...event.data,
      startDate: new Date(`${event.data.startDate}T00:00:00`).toISOString(),
      dueDate: new Date(`${event.data.dueDate}T00:00:00`).toISOString(),
    })
    open.value = false
  } catch {
    saveError.value = 'Could not save the issue. Check your connection and try again.'
  }
}
</script>

<template lang="pug">
u-modal(
  v-model:open="open"
  title="Create issue"
  description="Add a new issue to the board."
  :dismissible="!saving"
  :close="!saving"
  :ui="{ content: 'sm:max-w-5xl', footer: 'justify-end' }"
)
  template(#body)
    u-form(
      ref="issueForm"
      class="space-y-6"
      :state="form"
      :schema="createIssueFormSchema"
      @submit="handleSubmit"
      @error="handleError"
    )
      issue-fields(
        v-model="form"
        :members="members"
      )
      u-alert(
        v-if="saveError"
        :title="saveError"
        color="error"
        variant="subtle"
        role="alert"
      )
  template(#footer)
    u-button(
      color="neutral"
      variant="outline"
      :disabled="saving"
      @click="open = false"
    ) Cancel
    u-button(
      @click="issueForm?.submit()"
      :loading="saving"
    ) Save
</template>
