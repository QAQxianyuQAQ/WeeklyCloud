<script setup lang="ts">
import { MailCheck, Send } from 'lucide-vue-next'
import { ref } from 'vue'
import { ApiError, authApi } from '@/api'
import AuthUtilityShell from '@/components/AuthUtilityShell.vue'

const studentNo = ref('')
const busy = ref(false)
const sent = ref(false)
const error = ref('')

async function submit() {
  error.value = ''
  if (!/^[A-Za-z0-9]{9}$/.test(studentNo.value)) {
    error.value = '学号须为 9 位字母或数字'
    return
  }
  busy.value = true
  try {
    await authApi.forgotPassword({ studentNo: studentNo.value })
    sent.value = true
  } catch (reason) {
    error.value = reason instanceof ApiError ? reason.message : '请求失败，请稍后重试'
  } finally { busy.value = false }
}
</script>

<template>
  <AuthUtilityShell eyebrow="Password recovery" title="找回密码" description="重置链接会发送到账号绑定的学校邮箱，并在 30 分钟后失效。">
    <div v-if="sent" class="success-state">
      <MailCheck :size="34" aria-hidden="true" />
      <strong>请求已受理</strong>
      <p>如果账号已绑定邮箱，你将收到一封重置邮件。为保护账号信息，无论学号是否存在都不会在这里显示。</p>
    </div>
    <form v-else @submit.prevent="submit">
      <div class="field">
        <label for="forgot-student-no">学号</label>
        <input id="forgot-student-no" v-model.trim="studentNo" class="input" maxlength="9" autocomplete="username" autocapitalize="off" />
        <p class="field-error">{{ error }}</p>
      </div>
      <button class="btn btn-primary" type="submit" :disabled="busy">
        <Send :size="17" /> {{ busy ? '正在发送…' : '发送重置邮件' }}
      </button>
    </form>
  </AuthUtilityShell>
</template>

<style scoped>
form { display: grid; gap: 12px; }
.btn { width: 100%; }
.success-state { display: grid; justify-items: start; gap: 8px; color: var(--ink); border-left: 5px solid var(--electric-cyan); background: rgb(0 229 208 / 14%); padding: 16px; }
.success-state p { color: var(--ink-soft); font-size: 12px; }
</style>
