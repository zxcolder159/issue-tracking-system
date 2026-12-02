<script setup lang="ts">
import type { Issue } from '~/types/issue'

const props = defineProps<{ issue: Issue }>()
const assigneeName = computed(() => props.issue.assigneeName ?? 'Unassigned')
</script>

<template lang="pug">
u-card(
  as="button"
  type="button"
  class="issue-card w-full cursor-pointer text-left transition-colors hover:bg-elevated focus-visible:ring-2 focus-visible:ring-inset focus-visible:ring-primary focus-visible:outline-none"
  :style="{ viewTransitionName: `issue-${issue.id}` }"
  :ui="{ body: 'p-4 sm:p-4' }"
)
  h3(class="mb-3 break-words text-sm font-medium") {{ issue.title }}
  div(class="flex items-center gap-2")
    u-avatar(
      v-if="issue.assigneeUserId"
      :alt="assigneeName"
      size="2xs"
    )
    u-icon(
      class="text-dimmed"
      v-else
      name="i-lucide-user-round"
    )
    p(class="card-assignee text-xs text-muted") {{ assigneeName }}
</template>
