<script setup lang="ts">
import { workflowApi } from '~/services/workflow'
import type { Status } from '~/types/workflow'

const open = defineModel<boolean>('open', { required: true })
const props = defineProps<{ projectId: number; status: Status }>()
const emit = defineEmits<{ renamed: [] }>()
const { pending, error, execute } = useAction()
const form = reactive({ name: props.status.name })
watch(open, () => {
  form.name = props.status.name
  error.value = ''
})

async function handleSubmit() {
  if (!form.name.trim()) return
  if (await execute(() => workflowApi.renameStatus(props.projectId, props.status.id, form.name.trim()))) {
    open.value = false
    emit('renamed')
  }
}
</script>

<template lang="pug">
u-modal(
  v-model:open="open"
  title="Rename status"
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
          :disabled="!form.name.trim()"
        ) Save
</template>
