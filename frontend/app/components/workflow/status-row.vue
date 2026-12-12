<script setup lang="ts">
import type { Status } from '~/types/workflow'

const props = defineProps<{ status: Status; canManage: boolean; initial: boolean }>()
const emit = defineEmits<{ rename: [name: string]; remove: [] }>()
const isEditing = ref(false)
const statusName = ref(props.status.name)
watch(() => props.status.name, value => {
  statusName.value = value
  isEditing.value = false
})

function handleEdit() {
  statusName.value = props.status.name
  isEditing.value = true
}

function handleRename() {
  if (!statusName.value.trim()) return
  if (statusName.value.trim() === props.status.name) {
    isEditing.value = false
    return
  }
  emit('rename', statusName.value.trim())
}
</script>

<template lang="pug">
li(class="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-default p-3")
  form(
    v-if="isEditing && canManage"
    class="flex min-w-0 flex-1 items-center gap-2"
    @submit.prevent="handleRename"
  )
    u-input(
      class="min-w-0 flex-1"
      v-model="statusName"
      required
      maxlength="255"
      aria-label="Status name"
      autofocus
    )
    u-button(type="submit") Save
    u-button(
      color="neutral"
      variant="ghost"
      @click="isEditing = false"
    ) Cancel
  span(
    v-else
    class="min-w-0 flex-1 break-words text-sm font-medium"
  ) {{ status.name }}
  u-badge(
    v-if="initial"
    color="neutral"
    variant="subtle"
  ) New issues go here
  div(
    v-if="canManage && !isEditing"
    class="flex items-center gap-1"
  )
    u-button(
      icon="i-lucide-pencil"
      color="neutral"
      variant="ghost"
      :aria-label="`Rename ${status.name}`"
      @click="handleEdit"
    )
    u-button(
      icon="i-lucide-trash-2"
      color="error"
      variant="ghost"
      :aria-label="`Delete ${status.name}`"
      @click="emit('remove')"
    )
</template>
