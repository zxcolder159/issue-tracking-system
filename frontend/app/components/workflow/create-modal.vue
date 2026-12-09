<script setup lang="ts">
import type { Status } from '~/types/project'
import { roleOptions } from '~/constants/project'

const open = defineModel<boolean>('open', { required: true })
const props = defineProps<{ projectId: number; statuses: Status[] }>()
const emit = defineEmits<{ created: [] }>()
const { $api } = useNuxtApp()
const { pending, error, execute } = useAction()
const form = reactive({ name: '', connectToStatusIds: [] as number[], allowedRoles: roleOptions.map(role => role.value) })
const roleItems = [...roleOptions]
watch(open, () => {
  form.name = ''
  form.connectToStatusIds = []
  form.allowedRoles = roleOptions.map(role => role.value)
  error.value = ''
})

function handleConnectionChange(statusId: number, checked: boolean | 'indeterminate') {
  form.connectToStatusIds = checked === true
    ? [...form.connectToStatusIds, statusId]
    : form.connectToStatusIds.filter(id => id !== statusId)
}

async function handleSubmit() {
  if (!form.name.trim()) return
  if (await execute(() => $api(`/projects/${props.projectId}/statuses`, { method: 'POST', body: { ...form, name: form.name.trim() } }))) {
    open.value = false
    emit('created')
  }
}
</script>

<template lang="pug">
u-modal(
  v-model:open="open"
  title="Add status"
  description="Transitions work both ways. The new column is added at the end of the board."
  :dismissible="!pending"
  :close="!pending"
)
  template(#body)
    u-form(
      class="space-y-5"
      :state="form"
      :disabled="pending"
      @submit="handleSubmit"
    )
      u-form-field(
        label="Name"
        required
      )
        u-input(
          class="w-full"
          v-model="form.name"
          required
          maxlength="255"
          autofocus
        )
      fieldset
        legend(class="mb-2 text-sm font-medium") Connect to
        div(class="space-y-2")
          u-checkbox(
            v-for="status in statuses"
            :key="status.id"
            :label="status.name"
            :model-value="form.connectToStatusIds.includes(status.id)"
            @update:model-value="handleConnectionChange(status.id, $event)"
          )
      u-form-field(label="Roles")
        u-select-menu(
          class="w-full"
          v-model="form.allowedRoles"
          :items="roleItems"
          value-key="value"
          multiple
        )
      u-alert(
        v-if="error"
        :title="error"
        color="error"
        role="alert"
      )
      div(class="flex justify-end gap-2")
        u-button(
          color="neutral"
          variant="outline"
          :disabled="pending"
          @click="open = false"
        ) Cancel
        u-button(
          type="submit"
          :loading="pending"
          :disabled="!form.name.trim() || (!!form.connectToStatusIds.length && !form.allowedRoles.length)"
        ) Add
</template>
