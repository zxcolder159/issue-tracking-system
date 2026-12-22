<script setup lang="ts">
import MarkdownIt from 'markdown-it'

defineProps<{ readonly?: boolean }>()
const description = defineModel<string>({ required: true })
const editor = useTemplateRef('editor')
const preview = ref(false)
const markdown = new MarkdownIt('zero').enable(['emphasis', 'link'])
markdown.validateLink = url => /^https?:\/\//i.test(url)
const html = computed(() => markdown.renderInline(description.value))

const formats = [
  { label: 'Bold', icon: 'i-lucide-bold', wrap: (text: string) => ['**', text, '**'] as const },
  { label: 'Italic', icon: 'i-lucide-italic', wrap: (text: string) => ['*', text, '*'] as const },
  { label: 'Link', icon: 'i-lucide-link', wrap: (text: string) => [`[${text}](`, 'https://', ')'] as const },
]

async function handleFormat(format: typeof formats[number]) {
  const input = editor.value?.textareaRef
  if (!input) return
  const { selectionStart: start, selectionEnd: end, value } = input
  const text = value.slice(start, end) || 'text'
  const [before, selection, after] = format.wrap(text)
  description.value = value.slice(0, start) + before + selection + after + value.slice(end)
  await nextTick()
  const offset = start + before.length
  input.focus()
  input.setSelectionRange(offset, offset + selection.length)
}
</script>

<template lang="pug">
div(class="space-y-2")
  div(v-if="!readonly" class="flex items-center gap-1")
    u-button(
      v-for="format in formats"
      :key="format.label"
      :icon="format.icon"
      :aria-label="format.label"
      color="neutral"
      variant="ghost"
      size="xs"
      :disabled="preview"
      @click="handleFormat(format)"
    )
    u-button(
      class="ml-auto"
      size="xs"
      variant="soft"
      @click="preview = !preview"
    ) {{ preview ? 'Write' : 'Preview' }}
  div(
    v-if="preview || readonly"
    class="min-h-72 rounded-md border border-default p-3 text-sm whitespace-pre-wrap wrap-anywhere [&_a]:text-primary [&_a]:underline"
    v-html="html || 'No description'"
  )
  u-textarea#description(
    v-else
    ref="editor"
    class="w-full"
    v-model="description"
    :rows="13"
    placeholder="Add a description…"
    :ui="{ base: 'resize-y' }"
  )
</template>
