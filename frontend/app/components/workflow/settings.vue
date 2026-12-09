<script setup lang="ts">
import { workflowSchema } from '~/schemas/project'

const props = defineProps<{ projectId: number; canManage: boolean }>()
const { $api } = useNuxtApp()
const { data: workflow, error, refresh } = useFetch(() => `/projects/${props.projectId}/lifecycle`, {
  $fetch: $api, server: false, transform: workflowSchema.parse,
})
</script>

<template lang="pug">
div(class="space-y-8")
  u-alert(
    v-if="error"
    :title="getApiErrorMessage(error)"
    color="error"
    :actions="[{ label: 'Retry', onClick: () => refresh() }]"
  )
  template(v-else-if="workflow")
    workflow-statuses(
      :project-id="projectId"
      :statuses="workflow.statuses"
      :can-manage="canManage"
      @updated="refresh()"
    )
    workflow-transitions(
      :project-id="projectId"
      :statuses="workflow.statuses"
      :transitions="workflow.transitions"
      :can-manage="canManage"
      @updated="refresh()"
    )
  u-skeleton(
    v-else
    class="h-72"
  )
</template>
