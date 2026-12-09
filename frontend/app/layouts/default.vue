<script setup lang="ts">
import type { Project } from '~/types/project'

const route = useRoute()
const { currentUser, logout, isAdmin } = useAuth()
const { error, pending, execute } = useAction()
const { projects, lastProjectId, createProjectOpen, refresh } = useProjects()
const projectId = computed(() => Number(route.params.id) || undefined)
const projectItems = computed(() => [
  projects.value.map(project => ({
    label: project.name,
    to: `/projects/${project.id}`,
    checked: project.id === projectId.value,
    type: 'checkbox' as const,
  })),
  ...(isAdmin.value ? [[{
    label: 'Create project',
    icon: 'i-lucide-plus',
    onSelect: () => { createProjectOpen.value = true },
  }]] : []),
])
watch([projectId, projects], ([id, projects]) => {
  if (id && projects.some(project => project.id === id)) lastProjectId.value = id
}, { immediate: true })

async function handleCreated(project: Project) {
  await refresh()
  await navigateTo(`/projects/${project.id}`)
}

const projectName = computed(() => projects.value.find(project => project.id === projectId.value)?.name)
const accountItems = computed(() => [{
  label: 'Sign out',
  icon: 'i-lucide-log-out',
  disabled: pending.value,
  onSelect: handleLogout,
}])

function handleLogout() {
  return execute(logout)
}
</script>

<template lang="pug">
div(class="flex h-dvh min-w-0 flex-col")
  header(class="flex min-h-14 shrink-0 items-center justify-between gap-3 border-b border-default bg-muted px-4 py-3 sm:px-6")
    u-dropdown-menu(:items="projectItems")
      u-button(
        class="min-w-0 max-w-64"
        color="neutral"
        variant="outline"
        trailing-icon="i-lucide-chevron-down"
        :disabled="!projects.length && !isAdmin"
        :label="projectId ? `Project: ${projectName ?? 'Loading…'}` : 'Projects'"
        :ui="{ label: 'truncate' }"
      )
    div(class="flex min-w-0 items-center gap-2")
      u-button(
        v-if="projectId"
        :to="`/projects/${projectId}/settings`"
        color="neutral"
        variant="outline"
        icon="i-lucide-settings"
        aria-label="Project settings"
      )
        span(class="hidden sm:inline") Settings
      u-dropdown-menu(:items="accountItems")
        u-button(
          class="max-w-40"
          color="neutral"
          variant="outline"
          trailing-icon="i-lucide-chevron-down"
          :label="currentUser?.name"
          :loading="pending"
          :ui="{ label: 'truncate' }"
        )
  u-alert(
    v-if="error"
    :title="error"
    color="error"
  )
  slot
  project-create-modal(
    v-if="isAdmin"
    v-model:open="createProjectOpen"
    @created="handleCreated"
  )
</template>
