<script setup lang="ts">
import { computed } from 'vue'
import { renderMarkdown } from '@/utils/markdown'

const props = defineProps<{ source: string }>()
const html = computed(() => renderMarkdown(props.source))
</script>

<template>
  <!-- Content is sanitized in renderMarkdown before it reaches v-html. -->
  <div class="markdown-body" v-html="html" />
</template>

<style>
.markdown-body { overflow-wrap: anywhere; color: var(--ink-soft); line-height: 1.9; }
.markdown-body > * + * { margin-top: .8em; }
.markdown-body h1, .markdown-body h2, .markdown-body h3,
.markdown-body h4, .markdown-body h5, .markdown-body h6 {
  color: var(--ink);
  font-family: var(--font-rounded);
  line-height: 1.35;
}
.markdown-body h1 { font-size: 1.55em; }
.markdown-body h2 { font-size: 1.35em; }
.markdown-body h3 { font-size: 1.18em; }
.markdown-body blockquote {
  border-left: 4px solid var(--cloud-blue);
  background: rgb(184 203 232 / 16%);
  padding: .55em .9em;
}
.markdown-body pre {
  max-width: 100%;
  overflow: auto;
  color: var(--cloud);
  border-radius: 6px;
  background: var(--pop-black);
  padding: 12px 14px;
  font-size: .9em;
}
.markdown-body :not(pre) > code {
  border-radius: 3px;
  background: rgb(16 16 16 / 8%);
  padding: .1em .35em;
}
.markdown-body a { color: #007d74; font-weight: 700; text-decoration: underline; text-underline-offset: 3px; }
</style>
