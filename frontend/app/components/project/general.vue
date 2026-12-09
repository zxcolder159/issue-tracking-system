<script setup lang="ts">
import type { FormSubmitEvent } from '@nuxt/ui'
import type { Project, ProjectInput } from '~/types/project'
import { projectFormSchema } from '~/schemas/project'

const props = defineProps<{ project: Project; canManage: boolean }>()
const emit = defineEmits<{ updated: [] }>()
const { $api } = useNuxtApp()
const { isAdmin } = useAuth()
const { pending, error, execute } = useAction()
const deleteOpen = ref(false)
const form = reactive({ name: props.project.name, description: props.project.description ?? '' })
watch(() => props.project, project => { Object.assign(form, { name: project.name, description: project.description ?? '' }) })
const toast = useToast()

async function handleSubmit(event: FormSubmitEvent<ProjectInput>) {
  if (await execute(() => $api(`/projects/${props.project.id}`, { method: 'PUT', body: event.data }))) {
    emit('updated')
    await refreshNuxtData('projects')
    toast.add({ title: 'Project saved', color: 'success' })
  }
}

async function handleDelete() {
  await $api(`/projects/${props.project.id}`, { method: 'DELETE' })
  clearNuxtData('projects')
  await navigateTo('/')
}
</script>

<template lang="pug">
section(class="space-y-6")
  h2(class="text-lg font-semibold") Project details
  u-form(
    class="max-w-2xl space-y-5"
    :schema="projectFormSchema"
    :state="form"
    :disabled="!canManage"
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
      )
    u-form-field(
      label="Description"
      name="description"
    )
      u-textarea(
        class="w-full"
        v-model="form.description"
        :rows="5"
      )
    u-alert(
      v-if="error"
      :title="error"
      color="error"
      role="alert"
    )
    u-button(
      v-if="canManage"
      type="submit"
      :loading="pending"
    ) Save
  div(
    v-if="isAdmin"
    class="flex flex-wrap items-center justify-between gap-4 border-t border-default pt-6"
  )
    div
      h3(class="font-medium") Delete project
      p(class="mt-1 text-sm text-muted") The project and its issues will no longer be accessible.
    u-button(
      color="error"
      variant="outline"
      @click="deleteOpen = true"
    ) Delete project
  common-confirm-modal(
    v-model:open="deleteOpen"
    :title="`Delete ${project.name}?`"
    description="This closes access to the project and all its issues."
    confirm-label="Delete project"
    :action="handleDelete"
  )
</template>
