<script setup lang="ts">
const projectId = Number(useRoute().params.id)
definePageMeta({ key: route => route.path, validate: route => /^\d+$/.test(String(route.params.id)) && Number(route.params.id) > 0 })
const { project, members, error, refresh, canManage } = useProject(projectId)
useHead({ title: () => `Settings · ${project.value?.name ?? 'Project'}` })
const tab = ref('general')
const tabs = [
  { label: 'General', value: 'general', icon: 'i-lucide-settings' },
  { label: 'Members', value: 'members', icon: 'i-lucide-users' },
  { label: 'Lifecycle graph', value: 'workflow', icon: 'i-lucide-git-branch' },
]
</script>

<template lang="pug">
main(class="mx-auto w-full max-w-5xl space-y-6 overflow-y-auto p-4 sm:p-6")
  u-button(
    class="self-start"
    :to="`/projects/${projectId}`"
    icon="i-lucide-arrow-left"
    color="neutral"
    variant="link"
  ) Back to board
  h1(class="text-xl font-semibold") Project settings
  u-alert(
    v-if="error"
    :title="getApiErrorMessage(error)"
    color="error"
    :actions="[{ label: 'Retry', onClick: () => refresh() }]"
  )
  div(
    v-else-if="project && members"
    class="grid gap-6 md:grid-cols-[200px_minmax(0,1fr)]"
  )
    nav(
      class="flex gap-2 overflow-x-auto md:flex-col"
      aria-label="Project settings sections"
    )
      u-button(
        v-for="item in tabs"
        :key="item.value"
        class="shrink-0 justify-start"
        :icon="item.icon"
        :label="item.label"
        color="neutral"
        :variant="tab === item.value ? 'soft' : 'ghost'"
        :aria-current="tab === item.value ? 'page' : undefined"
        @click="tab = item.value"
      )
    div(class="min-w-0")
      project-general(
        v-if="tab === 'general'"
        :project="project"
        :can-manage="canManage"
        @updated="refresh()"
      )
      project-members(
        v-else-if="tab === 'members'"
        :project-id="projectId"
        :members="members"
        :can-manage="canManage"
        @updated="refresh()"
      )
      workflow-settings(
        v-else
        :project-id="projectId"
        :can-manage="canManage"
      )
  u-skeleton(
    v-else
    class="h-72"
  )
</template>
