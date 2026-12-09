<script setup lang="ts">
import type { FormSubmitEvent } from '@nuxt/ui'
import type { CreateProjectInput, Project } from '~/types/project'
import { createProjectSchema, projectSchema } from '~/schemas/project'

const open = defineModel<boolean>('open', { required: true })
const emit = defineEmits<{ created: [project: Project] }>()
const { $api } = useNuxtApp()
const { pending, error, execute } = useAction()
const form = reactive({ name: '', description: '', leadUserId: undefined as number | undefined })
watch(open, () => {
  Object.assign(form, { name: '', description: '', leadUserId: undefined })
  error.value = ''
})

async function handleSubmit(event: FormSubmitEvent<CreateProjectInput>) {
  await execute(async () => {
    const project = projectSchema.parse(await $api('/projects', { method: 'POST', body: event.data }))
    open.value = false
    emit('created', project)
  })
}
</script>

<template lang="pug">
u-modal(
  v-model:open="open"
  title="Create project"
  description="Choose a name and a project lead."
  :dismissible="!pending"
  :close="!pending"
)
  template(#body)
    u-form(
      class="space-y-5"
      :schema="createProjectSchema"
      :state="form"
      @submit="handleSubmit"
    )
      u-form-field(
        label="Name"
        name="name"
        required
      )
        u-input(
          class="w-full"
          v-model="form.name"
          autofocus
        )
      u-form-field(
        label="Description"
        name="description"
      )
        u-textarea(
          class="w-full"
          v-model="form.description"
          :rows="4"
        )
      u-form-field(
        label="Project lead"
        name="leadUserId"
        required
      )
        account-select(v-model="form.leadUserId")
      u-alert(
        v-if="error"
        :title="error"
        color="error"
        role="alert"
      )
      div(class="flex justify-end gap-2")
        u-button(
          color="neutral"
          variant="outline"
          :disabled="pending"
          @click="open = false"
        ) Cancel
        u-button(
        type="submit"
        :loading="pending"
      ) Create project
</template>
