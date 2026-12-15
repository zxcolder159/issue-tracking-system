<script setup lang="ts">
import type { BadgeProps } from '@nuxt/ui'
import type { Issue } from '~/types/issue'

defineProps<{ issues: Issue[] }>()
const emit = defineEmits<{ select: [issue: Issue] }>()

const priorityColors: Record<string, BadgeProps['color']> = {
  Critical: 'error',
  High: 'warning',
}
</script>

<template lang="pug">
div(class="min-h-0 overflow-auto rounded-lg border border-default")
  table(class="issue-table")
    thead
      tr
        th Name
        th Status
        th Assignee
        th Priority
        th Type
        th Start
        th Due
    tbody
      tr(
        v-for="issue in issues"
        :key="issue.id"
        class="cursor-pointer hover:bg-elevated/60"
        @click="emit('select', issue)"
      )
        td
          button(class="block max-w-sm truncate font-medium text-highlighted hover:underline" :title="issue.title") {{ issue.title }}
        td
          u-badge(color="neutral" variant="subtle") {{ issue.status }}
        td {{ issue.assigneeName ?? 'Unassigned' }}
        td
          u-badge(
            :color="priorityColors[issue.priority] ?? 'neutral'"
            variant="soft"
          ) {{ issue.priority }}
        td {{ issue.type }}
        td {{ formatIssueDate(issue.startDate) }}
        td {{ formatIssueDate(issue.dueDate) }}
</template>
