<script setup lang="ts">
import type { Issue } from '~/types/issue'

const props = defineProps<{ issues: Issue[] }>()
const emit = defineEmits<{ select: [issue: Issue] }>()
const timeline = useGantt(toRef(props, 'issues'))
</script>

<template lang="pug">
div(class="min-h-0 overflow-auto rounded-lg border border-default")
  div(class="relative min-w-[52rem] text-sm [--name:9rem] sm:[--name:12rem] lg:[--name:18rem]")
    div(class="sticky top-0 z-20 flex h-12 items-center bg-muted font-medium text-muted")
      div(class="sticky left-0 flex h-full w-(--name) shrink-0 items-center bg-muted px-4") Name
      div(
        v-for="tick in timeline.ticks"
        :key="tick.day"
        class="flex-1 px-2"
      ) {{ tick.label }}
    div(class="pointer-events-none absolute inset-y-0 right-0 left-(--name) flex")
      div(v-for="tick in timeline.ticks" :key="tick.day" class="flex-1 border-l border-default")
    button(
      v-for="row in timeline.rows"
      :key="row.issue.id"
      class="group flex h-12 w-full items-center border-t border-default text-left hover:bg-muted/60"
      :title="`${row.issue.title} · ${row.dates}`"
      @click="emit('select', row.issue)"
    )
      span(class="sticky left-0 z-10 flex h-full w-(--name) shrink-0 items-center border-r border-default bg-default px-4 font-medium group-hover:bg-muted")
        span(class="truncate") {{ row.issue.title }}
      span(class="relative flex h-full flex-1 items-center")
        span(
          class="absolute h-5 min-w-1 rounded bg-primary/80 group-hover:bg-primary"
          :style="{ left: row.left, width: row.width }"
        )
          span(class="sr-only") {{ row.dates }}
    div(class="pointer-events-none relative ml-(--name) h-10")
      span(
        class="absolute top-1 -translate-x-1/2 rounded bg-error px-2 py-0.5 text-xs font-medium text-white"
        :style="{ left: timeline.todayPosition }"
      ) Today
    div(class="pointer-events-none absolute inset-x-0 top-12 bottom-9 ml-(--name)")
      span(class="absolute h-full border-l-2 border-error" :style="{ left: timeline.todayPosition }")
</template>
