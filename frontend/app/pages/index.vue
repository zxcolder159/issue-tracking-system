<script setup lang="ts">
useHead({ title: 'Issue Tracker' })
const { isAdmin } = useAuth()
const { projects, lastProjectId, createProjectOpen, status, error, refresh } = useProjects()
const projectId = computed(() => projects.value.find(project => project.id === lastProjectId.value)?.id ?? projects.value[0]?.id)
watch([projectId, status], ([id, status]) => {
  if (status === 'success' && id) navigateTo(`/projects/${id}`, { replace: true })
}, { immediate: true })
</script>

<template lang="pug">
main(class="flex min-h-0 flex-1 items-center justify-center p-4 sm:p-6")
  u-alert(
    v-if="error"
    class="max-w-lg"
    :title="getApiErrorMessage(error)"
    color="error"
    :actions="[{ label: 'Retry', onClick: () => refresh() }]"
  )
  u-empty(
    v-else-if="status === 'success' && !projects.length"
    icon="i-lucide-folder"
    title="No projects yet"
    :description="isAdmin ? 'Create your first project to get started.' : 'Ask a project lead to add you to a project.'"
    :actions="isAdmin ? [{ label: 'Create project', icon: 'i-lucide-plus', onClick: () => { createProjectOpen = true } }] : []"
  )
  u-skeleton(
    v-else
    class="h-48 w-full max-w-lg"
  )
</template>
