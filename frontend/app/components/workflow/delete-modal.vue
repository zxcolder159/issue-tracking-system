<script setup lang="ts">
import { workflowApi } from '~/services/workflow'
import type { Status } from '~/types/workflow'

const open = defineModel<boolean>('open', { required: true })
const props = defineProps<{ projectId: number; status: Status; statuses: Status[] }>()
const emit = defineEmits<{ deleted: [] }>()
const targetStatusId = ref(0)
const statusOptions = computed(() => [
  { label: 'Do not move issues', value: 0 },
  ...props.statuses.filter(status => status.id !== props.status.id).map(status => ({ label: status.name, value: status.id })),
])
watch(open, () => { targetStatusId.value = 0 })

async function deleteStatus() {
  await workflowApi.deleteStatus(props.projectId, props.status.id, targetStatusId.value || undefined)
  emit('deleted')
}
</script>

<template lang="pug">
common-confirm-modal(
  v-model:open="open"
  :title="`Delete status ${status.name}?`"
  description="Move issues in this status to another column. Transitions with this status will be deleted too."
  confirm-label="Delete"
  :action="deleteStatus"
)
  u-form-field(label="Move issues to")
    u-select(
      class="w-full"
      v-model="targetStatusId"
      :items="statusOptions"
    )
</template>
