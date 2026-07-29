<script setup lang="ts">
import { CheckCircle2, KeyRound } from 'lucide-vue-next'
import { computed, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ApiError, authApi } from '@/api'
import AuthUtilityShell from '@/components/AuthUtilityShell.vue'

const route = useRoute()
const token = computed(() => typeof route.query.token === 'string' ? route.query.token : '')
const password = ref('')
const confirm = ref('')
const busy = ref(false)
const done = ref(false)
const error = ref('')

async function submit() {
  error.value = ''
  if (token.value.length < 32) return void (error.value = '重置链接无效或不完整')
  if (!/^(?=.*[A-Za-z])(?=.*[0-9]).{8,32}$/.test(password.value)) return void (error.value = '密码须为 8-32 位，且包含字母和数字')
  if (password.value !== confirm.value) return void (error.value = '两次输入的密码不一致')
  busy.value = true
  try {
    await authApi.resetPassword({ token: token.value, newPassword: password.value })
    done.value = true
  } catch (reason) {
    error.value = reason instanceof ApiError ? reason.message : '重置失败，请重新申请链接'
  } finally { busy.value = false }
}
</script>

<template>
  <AuthUtilityShell eyebrow="New password" title="设置新密码" description="完成后，其他设备上的现有登录会话将全部失效。">
    <div v-if="done" class="done">
      <CheckCircle2 :size="30" />
      <strong>密码已经更新</strong>
      <RouterLink class="btn btn-primary" :to="{ name: 'login' }">返回登录</RouterLink>
    </div>
    <form v-else @submit.prevent="submit">
      <div class="field">
        <label for="reset-password">新密码</label>
        <input id="reset-password" v-model="password" class="input" type="password" maxlength="32" autocomplete="new-password" />
      </div>
      <div class="field">
        <label for="reset-confirm">确认新密码</label>
        <input id="reset-confirm" v-model="confirm" class="input" type="password" maxlength="32" autocomplete="new-password" />
        <p class="field-error">{{ error }}</p>
      </div>
      <button class="btn btn-primary" type="submit" :disabled="busy"><KeyRound :size="17" /> {{ busy ? '正在更新…' : '更新密码' }}</button>
    </form>
  </AuthUtilityShell>
</template>

<style scoped>
form, .done { display: grid; gap: 14px; }
.btn { width: 100%; }
.done { justify-items: start; color: #006c63; }
</style>
