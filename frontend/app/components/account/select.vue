<script setup lang="ts">
import { accountSummarySchema } from '~/schemas/project'
import type { AccountSummary } from '~/types/project'

const selectedUserId = defineModel<number>()
const props = defineProps<{ projectId?: number }>()
const { $api } = useNuxtApp()
const searchTerm = ref('')
const matchingUsers = ref<AccountSummary[]>([])
const selectedOption = ref<{ label: string; value: number }>()
const pending = ref(false)
const error = ref('')
const items = computed(() => {
  const accounts = matchingUsers.value.map(user => ({ label: `${user.name} (${user.email})`, value: user.id }))
  return selectedOption.value ? [selectedOption.value, ...accounts.filter(user => user.value !== selectedOption.value?.value)] : accounts
})

watch(selectedOption, value => { selectedUserId.value = value?.value })
watch(selectedUserId, id => {
  if (selectedOption.value?.value !== id) selectedOption.value = undefined
})
watch(searchTerm, async (value, _, onCleanup) => {
  matchingUsers.value = []
  error.value = ''
  pending.value = false
  if (!value.trim()) return
  const abortController = new AbortController()
  onCleanup(() => abortController.abort())
  pending.value = true
  try {
    const path = props.projectId ? `/projects/${props.projectId}/member-candidates` : '/users'
    const response = await $api(path, { query: { q: value.trim() }, signal: abortController.signal })
    matchingUsers.value = accountSummarySchema.array().parse(response)
  } catch (cause) {
    if (!abortController.signal.aborted) error.value = getApiErrorMessage(cause)
  } finally {
    if (!abortController.signal.aborted) pending.value = false
  }
})
</script>

<template lang="pug">
div(class="space-y-2")
  u-select-menu(
    class="w-full"
    v-model="selectedOption"
    v-model:search-term="searchTerm"
    :items="items"
    :loading="pending"
    :ignore-filter="true"
    placeholder="Search by name or email"
    :search-input="{ placeholder: 'Name or email' }"
  )
    template(#empty) {{ searchTerm.trim() ? 'No accounts found' : 'Type a name or email to search' }}
  p(
    v-if="error"
    class="text-sm text-error"
    role="alert"
  ) {{ error }}
</template>
