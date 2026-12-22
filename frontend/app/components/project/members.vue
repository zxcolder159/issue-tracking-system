<script setup lang="ts">
import type { TableColumn } from '@nuxt/ui'
import { projectsApi } from '~/services/projects'
import type { Membership, ProjectRole } from '~/types/project'
import { roleOptions } from '~/constants/project'

const props = defineProps<{ projectId: number; members: Membership[]; canManage: boolean }>()
const emit = defineEmits<{ updated: [] }>()
const { error, pending, execute } = useAction()
const roleItems = [...roleOptions]
const memberForm = reactive({ userId: undefined as number | undefined, role: 'DEVELOPER' as ProjectRole })
const memberToRemove = ref<Membership>()
const removeOpen = ref(false)

const columns: TableColumn<Membership>[] = [
  { id: 'name', header: 'User', accessorFn: member => member.user.name },
  { id: 'email', header: 'Email', accessorFn: member => member.user.email },
  { accessorKey: 'role', header: 'Role' },
  { id: 'actions', meta: { class: { td: 'text-right' } } },
]

async function handleAdd() {
  const { userId, role } = memberForm
  if (!userId) return
  if (await execute(() => projectsApi.addMember(props.projectId, userId, role))) {
    memberForm.userId = undefined
    memberForm.role = 'DEVELOPER'
    emit('updated')
  }
}

async function handleRoleChange(member: Membership, role: ProjectRole) {
  if (await execute(() => projectsApi.changeRole(props.projectId, member.id, role))) {
    emit('updated')
  }
}

function handleRemoveRequest(member: Membership) {
  memberToRemove.value = member
  removeOpen.value = true
}

async function removeMember() {
  if (!memberToRemove.value) return
  await projectsApi.removeMember(props.projectId, memberToRemove.value.id)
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
  u-table(
    :data="members"
    :columns="columns"
    :column-visibility="{ actions: canManage }"
    caption="Project members"
  )
    template(#name-cell="{ row }")
      div(class="flex items-center gap-2 font-medium text-highlighted")
        u-avatar(:alt="row.original.user.name" size="xs")
        | {{ row.original.user.name }}
    template(#role-cell="{ row }")
      u-select(
        v-if="canManage"
        class="w-40"
        :model-value="row.original.role"
        :items="roleItems"
        :disabled="pending"
        :aria-label="`Role for ${row.original.user.name}`"
        @update:model-value="handleRoleChange(row.original, $event)"
      )
      span(v-else) {{ roleItems.find(option => option.value === row.original.role)?.label }}
    template(#actions-header)
      span(class="sr-only") Actions
    template(#actions-cell="{ row }")
      u-button(
        color="error"
        variant="ghost"
        :disabled="pending"
        :aria-label="`Remove ${row.original.user.name}`"
        @click="handleRemoveRequest(row.original)"
      ) Remove
  common-confirm-modal(
    v-model:open="removeOpen"
    :title="`Remove ${memberToRemove?.user.name ?? 'member'}?`"
    description="This member will lose access to the project. Existing issue history will be preserved."
    confirm-label="Remove"
    :action="removeMember"
  )
</template>
