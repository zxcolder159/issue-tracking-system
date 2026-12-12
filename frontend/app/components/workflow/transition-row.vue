<script setup lang="ts">
import type { ProjectRole } from '~/types/project'
import type { Transition, Status } from '~/types/workflow'
import { roleOptions } from '~/constants/project'

const props = defineProps<{
  transition: Transition
  statuses: Status[]
  canManage: boolean
  pending: boolean
}>()
const emit = defineEmits<{ save: [allowedRoles: ProjectRole[]]; remove: [] }>()
const allowedRoles = ref([...props.transition.allowedRoles])
const roleItems = [...roleOptions]
function haveSameRoles(first: ProjectRole[], second: ProjectRole[]) {
  return first.length === second.length && first.every(role => second.includes(role))
}

watch(() => props.transition.allowedRoles, (roles, previousRoles) => {
  if (haveSameRoles(allowedRoles.value, previousRoles)) allowedRoles.value = [...roles]
})
const hasRoleChanges = computed(() => !haveSameRoles(allowedRoles.value, props.transition.allowedRoles))
const transitionLabel = computed(() => [props.transition.fromStatusId, props.transition.toStatusId]
  .map(id => props.statuses.find(status => status.id === id)?.name ?? 'Deleted status').join(' ↔ '))
</script>

<template lang="pug">
li(class="grid gap-3 border-b border-default py-3 sm:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]")
  p(class="self-center break-words text-sm font-medium") {{ transitionLabel }}
  div(class="flex flex-wrap items-center gap-3")
    u-select-menu(
      class="min-w-56 flex-1"
      v-model="allowedRoles"
      :items="roleItems"
      value-key="value"
      multiple
      :disabled="!canManage || pending"
      :aria-label="`Allowed roles for ${transitionLabel}`"
    )
    u-button(
      v-if="canManage"
      :disabled="!hasRoleChanges || !allowedRoles.length || pending"
      @click="emit('save', allowedRoles)"
    ) Save roles
    u-button(
      v-if="canManage"
      color="error"
      variant="ghost"
      :disabled="pending"
      :aria-label="`Delete transition ${transitionLabel}`"
      @click="emit('remove')"
    ) Delete
</template>
