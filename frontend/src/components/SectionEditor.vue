<script setup lang="ts">
import { Bold, Code2, Italic, Link2, List, Quote } from 'lucide-vue-next'
import { nextTick, ref } from 'vue'

const props = withDefaults(defineProps<{
  modelValue: string
  number: string
  title: string
  placeholder: string
  tone: 'cyan' | 'red' | 'blue' | 'yellow'
  disabled?: boolean
}>(), { disabled: false })

const emit = defineEmits<{ 'update:modelValue': [value: string] }>()
const textarea = ref<HTMLTextAreaElement | null>(null)

function insert(before: string, after = '', fallback = '文本') {
  const element = textarea.value
  if (!element || props.disabled) return
  const start = element.selectionStart
  const end = element.selectionEnd
  const selected = props.modelValue.slice(start, end) || fallback
  emit('update:modelValue', `${props.modelValue.slice(0, start)}${before}${selected}${after}${props.modelValue.slice(end)}`)
  nextTick(() => {
    element.focus()
    element.setSelectionRange(start + before.length, start + before.length + selected.length)
  })
}

function prefixLines(prefix: string) {
  const element = textarea.value
  if (!element || props.disabled) return
  const start = element.selectionStart
  const end = element.selectionEnd
  const lineStart = props.modelValue.lastIndexOf('\n', Math.max(0, start - 1)) + 1
  const lineEndCandidate = props.modelValue.indexOf('\n', end)
  const lineEnd = lineEndCandidate < 0 ? props.modelValue.length : lineEndCandidate
  const block = props.modelValue.slice(lineStart, lineEnd) || '内容'
  const updated = block.split('\n').map((line) => `${prefix}${line}`).join('\n')
  emit('update:modelValue', `${props.modelValue.slice(0, lineStart)}${updated}${props.modelValue.slice(lineEnd)}`)
  nextTick(() => element.focus())
}
</script>

<template>
  <section class="section-editor" :class="`tone-${tone}`">
    <header>
      <span class="section-no">{{ number }}</span>
      <label :for="`section-${number}`">{{ title }}</label>
      <span class="section-count">{{ Array.from(modelValue).length }}</span>
    </header>
    <div class="markdown-toolbar" role="toolbar" :aria-label="`${title} Markdown 工具`">
      <button type="button" title="加粗" aria-label="加粗" :disabled="disabled" @click="insert('**', '**', '重点')"><Bold :size="16" /></button>
      <button type="button" title="斜体" aria-label="斜体" :disabled="disabled" @click="insert('*', '*', '强调')"><Italic :size="16" /></button>
      <button type="button" title="列表" aria-label="无序列表" :disabled="disabled" @click="prefixLines('- ')"><List :size="16" /></button>
      <button type="button" title="引用" aria-label="引用" :disabled="disabled" @click="prefixLines('> ')"><Quote :size="16" /></button>
      <button type="button" title="行内代码" aria-label="行内代码" :disabled="disabled" @click="insert('`', '`', 'code')"><Code2 :size="16" /></button>
      <button type="button" title="链接" aria-label="链接" :disabled="disabled" @click="insert('[', '](https://)', '链接文字')"><Link2 :size="16" /></button>
    </div>
    <textarea
      :id="`section-${number}`"
      ref="textarea"
      class="textarea"
      :value="modelValue"
      :placeholder="placeholder"
      :disabled="disabled"
      maxlength="5000"
      @input="emit('update:modelValue', ($event.target as HTMLTextAreaElement).value)"
    />
  </section>
</template>

<style scoped>
.section-editor { border-left: 5px solid; border-radius: 6px; background: rgb(16 16 16 / 5%); padding: 12px; }
.tone-cyan { border-color: var(--electric-cyan); }
.tone-red { border-color: var(--pop-red); }
.tone-blue { border-color: var(--cloud-blue); }
.tone-yellow { border-color: var(--pop-yellow); }
header { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; }
.section-no { display: grid; width: 24px; height: 24px; place-items: center; color: var(--cloud); border-radius: 50%; background: var(--pop-black); font-family: var(--font-impact); font-size: 10px; }
label { font-family: var(--font-rounded); font-size: 14px; font-weight: 900; }
.section-count { margin-left: auto; color: var(--ink-soft); font-family: var(--font-impact); font-size: 10px; }
.markdown-toolbar { display: flex; gap: 3px; margin: 0 0 6px; }
.markdown-toolbar button { display: grid; width: 32px; height: 30px; place-items: center; color: var(--ink-soft); border: 1px solid rgb(16 16 16 / 15%); border-radius: 4px; background: rgb(255 255 255 / 45%); cursor: pointer; }
.markdown-toolbar button:hover:not(:disabled) { color: var(--cloud); background: var(--pop-red); }
.markdown-toolbar button:disabled { opacity: .4; }
.textarea { min-height: 130px; background: rgb(255 255 255 / 58%); }
.textarea:disabled { cursor: not-allowed; opacity: .45; }
</style>
