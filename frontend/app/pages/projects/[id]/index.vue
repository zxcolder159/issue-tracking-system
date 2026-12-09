<script setup lang="ts">
const route = useRoute()
const projectId = Number(route.params.id)
definePageMeta({ key: route => route.path, validate: route => /^\d+$/.test(String(route.params.id)) && Number(route.params.id) > 0 })
const { project, members, error, refresh, canCreateIssue, canEditIssue, canManage } = useProject(projectId)
useHead({ title: () => `${project.value?.name ?? 'Project'} · Issue Tracker` })
</script>

<template lang="pug">
main(class="flex min-h-0 min-w-0 flex-1 flex-col gap-4 p-4 sm:p-6")
  u-alert(
    v-if="error"
    :title="getApiErrorMessage(error)"
    color="error"
    :actions="[{ label: 'Retry', onClick: () => refresh() }]"
  )
  template(v-else-if="project && members")
    issue-project-board(
      :project-id="projectId"
      :can-manage="canManage"
      :can-create="canCreateIssue"
      :can-edit-issue="canEditIssue"
    )
  u-skeleton(
    v-else
    class="h-full min-h-40"
  )
</template>
