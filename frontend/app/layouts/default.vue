<script setup lang="ts">
const { currentUser, logout } = useAuth()
const { error, pending, execute } = useAction()

function handleLogout() {
  return execute(logout)
}
</script>

<template lang="pug">
div(class="flex h-dvh min-w-0 flex-col")
  header(class="flex min-h-14 shrink-0 flex-wrap items-center justify-between gap-3 border-b border-default px-4 py-3 sm:px-6")
    nuxt-link(
      class="text-sm font-semibold"
      to="/"
    ) Issue Tracker
    div(class="flex min-w-0 items-center gap-3")
      span(class="truncate text-sm text-muted") {{ currentUser?.name }}
      u-button(
        to="/"
        color="neutral"
        variant="ghost"
        icon="i-lucide-folder"
      ) Projects
      u-button(
        color="neutral"
        variant="ghost"
        icon="i-lucide-log-out"
        :loading="pending"
        @click="handleLogout"
      ) Sign out
  u-alert(
    v-if="error"
    :title="error"
    color="error"
  )
  slot
</template>
