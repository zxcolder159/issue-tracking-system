<script setup lang="ts">
const open = defineModel<boolean>('open', { required: true })
const props = defineProps<{
  title: string
  description: string
  confirmLabel?: string
  disabled?: boolean
  action: () => Promise<unknown>
}>()
const { error, pending, execute } = useAction()
watch(open, () => { error.value = '' })

async function handleConfirm() {
  if (await execute(props.action)) {
    open.value = false
  }
}
</script>

<template lang="pug">
u-modal(
  v-model:open="open"
  :title="title"
  :description="description"
  :dismissible="!pending"
  :close="!pending"
  :ui="{ footer: 'justify-end' }"
)
  template(#body)
    slot
    u-alert(
      v-if="error"
      :title="error"
      color="error"
      role="alert"
    )
  template(#footer)
    u-button(
      color="neutral"
      variant="outline"
      :disabled="pending"
      @click="open = false"
    ) Cancel
    u-button(
      color="error"
      :loading="pending"
      :disabled="disabled"
      @click="handleConfirm"
    ) {{ confirmLabel ?? 'Confirm' }}
</template>
