<script setup lang="ts">
import type { Membership, ProjectRole } from '~/types/project'
import { roleOptions } from '~/constants/project'

const props = defineProps<{ projectId: number; members: Membership[]; canManage: boolean }>()
const emit = defineEmits<{ updated: [] }>()
const { $api } = useNuxtApp()
const { error, pending, execute } = useAction()
const roleItems = [...roleOptions]
const memberForm = reactive({ userId: undefined as number | undefined, role: 'DEVELOPER' as ProjectRole })
const memberToRemove = ref<Membership>()
const removeOpen = ref(false)

async function handleAdd() {
  if (!memberForm.userId) return
  if (await execute(() => $api(`/projects/${props.projectId}/members`, { method: 'POST', body: memberForm }))) {
    memberForm.userId = undefined
    memberForm.role = 'DEVELOPER'
    emit('updated')
  }
}

async function handleRoleChange(member: Membership, role: ProjectRole) {
  if (await execute(() => $api(`/projects/${props.projectId}/members/${member.id}`, { method: 'PUT', body: { role } }))) {
    emit('updated')
  }
}

function handleRemoveRequest(member: Membership) {
  memberToRemove.value = member
  removeOpen.value = true
}

async function removeMember() {
  await $api(`/projects/${props.projectId}/members/${memberToRemove.value?.id}`, { method: 'DELETE' })
  emit('updated')
}
</script>

<template lang="pug">
section(class="space-y-6")
  h2(
    v-if="canManage"
    class="text-lg font-semibold"
  ) Add member
  u-form(
    v-if="canManage"
    class="flex flex-wrap items-end gap-3 rounded-lg border border-default p-4"
    :state="memberForm"
    @submit="handleAdd"
  )
    u-form-field(
      class="min-w-60 flex-1"
      label="User name or email"
      name="userId"
    )
      account-select(
        v-model="memberForm.userId"
        :project-id="projectId"
      )
    u-form-field(label="Role")
      u-select(
        class="w-40"
        v-model="memberForm.role"
        :items="roleItems"
      )
    u-button(
      type="submit"
      :disabled="!memberForm.userId"
      :loading="pending"
    ) Add
  u-alert(
    v-if="error"
    :title="error"
    color="error"
    role="alert"
  )
  div(class="overflow-x-auto")
    table(class="w-full text-left text-sm")
      thead(class="border-b border-default text-muted")
        tr
          th(class="px-3 py-3 font-medium") User
          th(class="px-3 py-3 font-medium") Email
          th(class="px-3 py-3 font-medium") Role
          th(class="px-3 py-3 font-medium")
            span(class="sr-only") Actions
      tbody(class="divide-y divide-default")
        tr(
          v-for="member in members"
          :key="member.id"
        )
          td(class="px-3 py-3 font-medium") {{ member.user.name }}
          td(class="px-3 py-3 text-muted") {{ member.user.email }}
          td(class="px-3 py-3")
            u-select(
              v-if="canManage"
              class="w-40"
              :model-value="member.role"
              :items="roleItems"
              :disabled="pending"
              :aria-label="`Role for ${member.user.name}`"
              @update:model-value="handleRoleChange(member, $event)"
            )
            span(v-else) {{ roleItems.find(option => option.value === member.role)?.label }}
          td(class="px-3 py-3 text-right")
            u-button(
              v-if="canManage"
              color="error"
              variant="ghost"
              :disabled="pending"
              :aria-label="`Remove ${member.user.name}`"
              @click="handleRemoveRequest(member)"
            ) Remove
  common-confirm-modal(
    v-model:open="removeOpen"
    :title="`Remove ${memberToRemove?.user.name ?? 'member'}?`"
    description="This member will lose access to the project. Existing issue history will be preserved."
    confirm-label="Remove"
    :action="removeMember"
  )
</template>
