<script setup lang="ts">
import { workflowApi } from '~/services/workflow'

const props = defineProps<{ projectId: number; canManage: boolean }>()
const { data: workflow, error, refresh } = workflowApi.useWorkflow(() => props.projectId)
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
