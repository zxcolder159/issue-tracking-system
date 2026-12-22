<script setup lang="ts">
import { workflowApi } from '~/services/workflow'
import type { Status } from '~/types/workflow'

const open = defineModel<boolean>('open', { required: true })
const props = defineProps<{ projectId: number; status: Status; statuses: Status[] }>()
const emit = defineEmits<{ deleted: [] }>()
const targetStatusId = ref<number>()
const { data, error, status: requestStatus } = workflowApi.useDeletionPreview(props.projectId, props.status.id)
const targets = computed(() => props.statuses.filter(status => status.id !== props.status.id))
const ready = computed(() => requestStatus.value === 'success' && data.value?.canDelete
  && (!data.value.issueCount || !!targetStatusId.value))

async function deleteStatus() {
  await workflowApi.deleteStatus(props.projectId, props.status.id, targetStatusId.value)
  emit('deleted')
}
</script>

<template lang="pug">
common-confirm-modal(
  v-model:open="open"
  :title="`Delete status ${status.name}?`"
  description="Transitions with this status will be deleted too."
  confirm-label="Delete"
  :disabled="!ready"
  :action="deleteStatus"
)
  u-alert(v-if="error" color="error" :title="getApiErrorMessage(error)")
  u-skeleton(v-else-if="!data || requestStatus === 'pending'" class="h-16")
  p(v-else-if="!data.canDelete") The only status in a project cannot be deleted.
  div(v-else class="space-y-4")
    p {{ data.issueCount }} {{ data.issueCount === 1 ? 'issue' : 'issues' }} in this status.
    u-form-field(v-if="data.issueCount" label="Move issues to" required)
      u-select(
        class="w-full"
        v-model="targetStatusId"
        :items="targets"
        value-key="id"
        label-key="name"
        placeholder="Choose a status"
      )
    u-alert(
      v-if="data.disconnectsGraph"
      color="warning"
      title="Deleting this status will disconnect parts of the workflow."
      description="Some statuses will no longer be reachable from others."
    )
</template>
