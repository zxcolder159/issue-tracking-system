<script setup lang="ts">
import { workflowApi } from '~/services/workflow'
import type { ProjectRole } from '~/types/project'
import type { Transition, Status } from '~/types/workflow'
import { roleOptions } from '~/constants/project'

const props = defineProps<{
  projectId: number
  statuses: Status[]
  transitions: Transition[]
  canManage: boolean
}>()
const emit = defineEmits<{ updated: [] }>()
const { pending, error, execute } = useAction()
const roleItems = [...roleOptions]
const form = reactive({
  fromStatusId: undefined as number | undefined,
  toStatusId: undefined as number | undefined,
  allowedRoles: roleOptions.map(role => role.value),
})
const statusOptions = computed(() => props.statuses.map(status => ({ label: status.name, value: status.id })))
const targetStatusOptions = computed(() => statusOptions.value.filter(option => option.value !== form.fromStatusId))
const transitionToDelete = ref<Transition>()
const deleteOpen = ref(false)
watch(() => form.fromStatusId, () => { form.toStatusId = undefined })

async function handleCreate() {
  const { fromStatusId, toStatusId, allowedRoles } = form
  if (!fromStatusId || !toStatusId) return
  const input = { fromStatusId, toStatusId, allowedRoles }
  if (await execute(() => workflowApi.createTransition(props.projectId, input))) {
    form.fromStatusId = undefined
    form.toStatusId = undefined
    emit('updated')
  }
}

async function handleRoleChange(transition: Transition, allowedRoles: ProjectRole[]) {
  if (await execute(() => workflowApi.updateTransition(props.projectId, transition.id, allowedRoles))) {
    emit('updated')
  }
}

function handleDeleteRequest(transition: Transition) {
  transitionToDelete.value = transition
  deleteOpen.value = true
}

async function deleteTransition() {
  if (!transitionToDelete.value) return
  await workflowApi.deleteTransition(props.projectId, transitionToDelete.value.id)
  emit('updated')
}
</script>

<template lang="pug">
section(class="space-y-4")
  div
    h2(class="text-lg font-semibold") Transitions
    p(class="mt-1 text-sm text-muted") A transition works both ways for the selected roles.
  u-alert(
    v-if="error"
    :title="error"
    color="error"
    role="alert"
  )
  u-form(
    v-if="canManage"
    class="flex flex-wrap items-end gap-3"
    :state="form"
    @submit="handleCreate"
  )
    div(class="grid flex-1 gap-3 sm:grid-cols-2")
      u-form-field(label="Status")
        u-select(
          class="w-full"
          v-model="form.fromStatusId"
          :items="statusOptions"
          placeholder="Choose status"
        )
      u-form-field(label="Status")
        u-select(
          class="w-full"
          v-model="form.toStatusId"
          :items="targetStatusOptions"
          placeholder="Choose status"
        )
    u-form-field(
      class="min-w-48 flex-1"
      label="Roles"
    )
      u-select-menu(
        class="w-full"
        v-model="form.allowedRoles"
        :items="roleItems"
        value-key="value"
        multiple
      )
    u-button(
      type="submit"
      :disabled="!form.fromStatusId || !form.toStatusId || !form.allowedRoles.length"
      :loading="pending"
    ) Add
  div(class="hidden grid-cols-2 gap-3 border-b border-default pb-2 text-sm text-muted sm:grid")
    span Transition
    span Allowed roles
  ul(class="space-y-2")
    workflow-transition-row(
      v-for="transition in transitions"
      :key="transition.id"
      :transition="transition"
      :statuses="statuses"
      :can-manage="canManage"
      :pending="pending"
      @save="handleRoleChange(transition, $event)"
      @remove="handleDeleteRequest(transition)"
    )
  p(
    v-if="!transitions.length"
    class="text-sm text-muted"
  ) No transitions. Issues cannot move between statuses yet.
  common-confirm-modal(
    v-model:open="deleteOpen"
    title="Delete transition?"
    description="Issues will no longer be able to move along this connection."
    confirm-label="Delete"
    :action="deleteTransition"
  )
</template>
