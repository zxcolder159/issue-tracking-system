<script setup lang="ts">
import { workflowApi } from '~/services/workflow'
import type { Status } from '~/types/workflow'

const props = defineProps<{ projectId: number; statuses: Status[]; canManage: boolean }>()
const emit = defineEmits<{ updated: [] }>()
const { pending, error, execute } = useAction()
const createOpen = ref(false)
const statusToDelete = ref<Status>()
const deleteOpen = ref(false)

async function handleRename(status: Status, name: string) {
  if (await execute(() => workflowApi.renameStatus(props.projectId, status.id, name))) emit('updated')
}

function handleDeleteRequest(status: Status) {
  statusToDelete.value = status
  deleteOpen.value = true
}
</script>

<template lang="pug">
section(class="space-y-4")
  div
    h2(class="text-lg font-semibold") Statuses
    p(class="mt-1 text-sm text-muted") Drag column headers on the board to change their order.
  u-alert(
    v-if="error"
    :title="error"
    color="error"
    role="alert"
  )
  fieldset(
    class="space-y-4"
    :disabled="pending"
  )
    ul(class="space-y-2")
      workflow-status-row(
        v-for="status in statuses"
        :key="status.id"
        :status="status"
        :initial="status.id === statuses[0]?.id"
        :can-manage="canManage"
        @rename="handleRename(status, $event)"
        @remove="handleDeleteRequest(status)"
      )
    u-button(
      v-if="canManage"
      icon="i-lucide-plus"
      color="neutral"
      variant="outline"
      @click="createOpen = true"
    ) Add status
  workflow-create-modal(
    v-if="canManage"
    v-model:open="createOpen"
    :project-id="projectId"
    :statuses="statuses"
    @created="emit('updated')"
  )
  workflow-delete-modal(
    v-if="statusToDelete && deleteOpen"
    v-model:open="deleteOpen"
    :project-id="projectId"
    :status="statusToDelete"
    :statuses="statuses"
    @deleted="emit('updated')"
  )
</template>
