<script setup lang="ts">
import { ArrowRight, Eye, EyeOff, LockKeyhole, ShieldCheck } from 'lucide-vue-next'
import { computed, nextTick, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError, departmentsApi, type Department } from '@/api'
import BrandMark from '@/components/BrandMark.vue'
import { useSessionStore } from '@/stores/session'
import { useUiStore } from '@/stores/ui'

const STATIC_DEPARTMENTS: Department[] = [
  { id: '1', code: 'TECH', name: '技术部' },
  { id: '2', code: 'PR', name: '宣传部' },
  { id: '3', code: 'ACADEMIC', name: '学术部' },
  { id: '4', code: 'OUTREACH', name: '外联部' },
  { id: '5', code: 'OFFICE', name: '办公室' },
]

const session = useSessionStore()
const ui = useUiStore()
const route = useRoute()
const router = useRouter()
const mode = ref<'login' | 'register'>('login')
const showPassword = ref(false)
const showConfirm = ref(false)
const formError = ref('')
const formShaking = ref(false)
const busy = ref(false)
const departments = ref<Department[]>(STATIC_DEPARTMENTS)

const loginForm = reactive({ studentNo: '', password: '', rememberMe: false })
const registerForm = reactive({ name: '', studentNo: '', departmentId: '1', schoolEmail: '', password: '', confirm: '' })
const touched = reactive<Record<string, boolean>>({})

const studentPattern = /^[A-Za-z0-9]{9}$/
const passwordPattern = /^(?=.*[A-Za-z])(?=.*[0-9]).{8,32}$/

const loginErrors = computed(() => ({
  studentNo: !loginForm.studentNo ? '请输入学号' : studentPattern.test(loginForm.studentNo) ? '' : '学号须为 9 位字母或数字',
  password: !loginForm.password ? '请输入密码' : passwordPattern.test(loginForm.password) ? '' : '密码须为 8-32 位，且包含字母和数字',
}))

const registerErrors = computed(() => ({
  name: !registerForm.name.trim() ? '请输入姓名' : registerForm.name.trim().length >= 2 ? '' : '姓名至少 2 个字',
  studentNo: !registerForm.studentNo ? '请输入学号' : studentPattern.test(registerForm.studentNo) ? '' : '学号须为 9 位字母或数字',
  email: registerForm.schoolEmail && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(registerForm.schoolEmail) ? '请输入有效的学校邮箱' : '',
  password: !registerForm.password ? '请设置密码' : passwordPattern.test(registerForm.password) ? '' : '密码须为 8-32 位，且包含字母和数字',
  confirm: registerForm.confirm !== registerForm.password ? '两次输入的密码不一致' : '',
}))

async function switchMode(next: 'login' | 'register') {
  mode.value = next
  formError.value = ''
  Object.keys(touched).forEach((key) => delete touched[key])
  if (next === 'register') {
    try { departments.value = await departmentsApi.list() } catch { /* Registration uses stable seeded departments. */ }
  }
  await nextTick()
  document.querySelector<HTMLInputElement>(next === 'login' ? '#login-student-no' : '#register-name')?.focus()
}

function touchAll(keys: string[]) { keys.forEach((key) => { touched[key] = true }) }

function shake() {
  formShaking.value = false
  requestAnimationFrame(() => { formShaking.value = true })
  window.setTimeout(() => { formShaking.value = false }, 380)
}

function authError(error: unknown) {
  if (error instanceof ApiError) {
    if (error.code === 'INVALID_CREDENTIALS' || error.code === 'RATE_LIMITED' || error.status === 401) return '学号或密码不正确'
    return error.message
  }
  return '暂时无法连接服务，请稍后重试'
}

async function submitLogin() {
  touchAll(['loginStudentNo', 'loginPassword'])
  if (loginErrors.value.studentNo || loginErrors.value.password) return shake()
  busy.value = true
  formError.value = ''
  try {
    await session.login(loginForm)
    ui.toast(`欢迎回来，${session.user?.name}`, 'success')
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/')
      ? route.query.redirect
      : '/'
    await router.replace(redirect)
  } catch (error) {
    formError.value = authError(error)
    shake()
  } finally {
    busy.value = false
  }
}

async function submitRegister() {
  touchAll(['registerName', 'registerStudentNo', 'registerEmail', 'registerPassword', 'registerConfirm'])
  if (Object.values(registerErrors.value).some(Boolean)) return shake()
  busy.value = true
  formError.value = ''
  try {
    await session.register({
      name: registerForm.name.trim(),
      studentNo: registerForm.studentNo,
      departmentId: registerForm.departmentId,
      schoolEmail: registerForm.schoolEmail.trim() || null,
      password: registerForm.password,
    })
    ui.toast('账号创建成功，欢迎加入院科协', 'success')
    await router.replace({ name: 'feed' })
  } catch (error) {
    formError.value = error instanceof ApiError ? error.message : '注册失败，请稍后重试'
    shake()
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="auth-page">
    <div class="cloud-scene" aria-hidden="true">
      <!-- generated pop-art stickers replace the old CSS blobs -->
      <img class="scene-sun" src="/stickers/sun.png" alt="" />
      <img class="scene-cloud c1" src="/stickers/cloud-deco.png" alt="" />
      <img class="scene-cloud c2" src="/stickers/cloud-deco.png" alt="" />
      <img class="auth-sticker camera" src="/stickers/camera.png" alt="" />
      <img class="auth-sticker flower" src="/stickers/flower.png" alt="" />
    </div>

    <section class="auth-shell" :class="{ shake: formShaking }" aria-labelledby="auth-heading">
      <div class="auth-story">
        <BrandMark />
        <div class="story-copy">
          <p class="eyebrow">NJUPT · SACC</p>
          <h1>让每一周<br /><em>被看见</em></h1>
          <p>计软网安院科协的工作记录、经验沉淀与回应，都在这片云上。</p>
        </div>
        <div class="privacy-note">
          <ShieldCheck :size="18" aria-hidden="true" />
          <span>仅院科协成员可访问，登录凭证不会存入浏览器脚本存储。</span>
        </div>
      </div>

      <div class="auth-form-wrap">
        <div class="mode-tabs" role="tablist" aria-label="账号操作">
          <button type="button" role="tab" :aria-selected="mode === 'login'" @click="switchMode('login')">登录</button>
          <button type="button" role="tab" :aria-selected="mode === 'register'" @click="switchMode('register')">注册</button>
        </div>

        <form v-if="mode === 'login'" novalidate aria-labelledby="auth-heading" @submit.prevent="submitLogin">
          <div class="form-heading">
            <p class="eyebrow">Welcome back</p>
            <h2 id="auth-heading">回到云上</h2>
          </div>

          <div class="field dark-field">
            <label for="login-student-no">学号</label>
            <input
              id="login-student-no"
              v-model.trim="loginForm.studentNo"
              class="input"
              type="text"
              maxlength="9"
              autocomplete="username"
              autocapitalize="off"
              spellcheck="false"
              placeholder="9 位字母或数字"
              :aria-invalid="Boolean(touched.loginStudentNo && loginErrors.studentNo)"
              aria-describedby="login-student-error"
              @blur="touched.loginStudentNo = true"
            />
            <p id="login-student-error" class="field-error">{{ touched.loginStudentNo ? loginErrors.studentNo : '' }}</p>
          </div>

          <div class="field dark-field">
            <label for="login-password">密码</label>
            <div class="password-field">
              <input
                id="login-password"
                v-model="loginForm.password"
                class="input"
                :type="showPassword ? 'text' : 'password'"
                maxlength="32"
                autocomplete="current-password"
                placeholder="8-32 位，含字母与数字"
                :aria-invalid="Boolean(touched.loginPassword && loginErrors.password)"
                aria-describedby="login-password-error"
                @blur="touched.loginPassword = true"
              />
              <button type="button" :aria-label="showPassword ? '隐藏密码' : '显示密码'" @click="showPassword = !showPassword">
                <EyeOff v-if="showPassword" :size="18" aria-hidden="true" />
                <Eye v-else :size="18" aria-hidden="true" />
              </button>
            </div>
            <p id="login-password-error" class="field-error">{{ touched.loginPassword ? loginErrors.password : '' }}</p>
          </div>

          <div class="form-options">
            <label><input v-model="loginForm.rememberMe" type="checkbox" /> 记住我 30 天</label>
            <RouterLink :to="{ name: 'forgot-password' }">忘记密码</RouterLink>
          </div>

          <p v-if="formError" class="error-banner" role="alert"><LockKeyhole :size="17" /> {{ formError }}</p>
          <button class="btn btn-primary submit-button" type="submit" :disabled="busy">
            {{ busy ? '正在验证…' : '登录' }} <ArrowRight v-if="!busy" :size="18" aria-hidden="true" />
          </button>
        </form>

        <form v-else novalidate aria-labelledby="register-heading" @submit.prevent="submitRegister">
          <div class="form-heading">
            <p class="eyebrow">Join the cloud</p>
            <h2 id="register-heading">加入院科协</h2>
          </div>
          <p class="member-note">新账号固定注册为干事，部长和主席团权限由管理员分配。</p>

          <div class="form-grid">
            <div class="field dark-field">
              <label for="register-name">姓名</label>
              <input id="register-name" v-model.trim="registerForm.name" class="input" maxlength="30" autocomplete="name" :aria-invalid="Boolean(touched.registerName && registerErrors.name)" aria-describedby="register-name-error" @blur="touched.registerName = true" />
              <p id="register-name-error" class="field-error">{{ touched.registerName ? registerErrors.name : '' }}</p>
            </div>
            <div class="field dark-field">
              <label for="register-student-no">学号</label>
              <input id="register-student-no" v-model.trim="registerForm.studentNo" class="input" maxlength="9" autocomplete="username" autocapitalize="off" spellcheck="false" :aria-invalid="Boolean(touched.registerStudentNo && registerErrors.studentNo)" aria-describedby="register-student-error" @blur="touched.registerStudentNo = true" />
              <p id="register-student-error" class="field-error">{{ touched.registerStudentNo ? registerErrors.studentNo : '' }}</p>
            </div>
          </div>

          <div class="form-grid">
            <div class="field dark-field">
              <label for="register-department">部门</label>
              <select id="register-department" v-model="registerForm.departmentId" class="select">
                <option v-for="department in departments" :key="department.id" :value="department.id">{{ department.name }}</option>
              </select>
              <p class="field-error" />
            </div>
            <div class="field dark-field">
              <label for="register-email">学校邮箱（选填）</label>
              <input id="register-email" v-model.trim="registerForm.schoolEmail" class="input" type="email" maxlength="254" autocomplete="email" :aria-invalid="Boolean(touched.registerEmail && registerErrors.email)" aria-describedby="register-email-error" @blur="touched.registerEmail = true" />
              <p id="register-email-error" class="field-error">{{ touched.registerEmail ? registerErrors.email : '' }}</p>
            </div>
          </div>

          <div class="form-grid">
            <div class="field dark-field">
              <label for="register-password">设置密码</label>
              <div class="password-field">
                <input id="register-password" v-model="registerForm.password" class="input" :type="showPassword ? 'text' : 'password'" maxlength="32" autocomplete="new-password" :aria-invalid="Boolean(touched.registerPassword && registerErrors.password)" aria-describedby="register-password-error" @blur="touched.registerPassword = true" />
                <button type="button" :aria-label="showPassword ? '隐藏密码' : '显示密码'" @click="showPassword = !showPassword"><EyeOff v-if="showPassword" :size="18" /><Eye v-else :size="18" /></button>
              </div>
              <p id="register-password-error" class="field-error">{{ touched.registerPassword ? registerErrors.password : '' }}</p>
            </div>
            <div class="field dark-field">
              <label for="register-confirm">确认密码</label>
              <div class="password-field">
                <input id="register-confirm" v-model="registerForm.confirm" class="input" :type="showConfirm ? 'text' : 'password'" maxlength="32" autocomplete="new-password" :aria-invalid="Boolean(touched.registerConfirm && registerErrors.confirm)" aria-describedby="register-confirm-error" @blur="touched.registerConfirm = true" />
                <button type="button" :aria-label="showConfirm ? '隐藏密码' : '显示密码'" @click="showConfirm = !showConfirm"><EyeOff v-if="showConfirm" :size="18" /><Eye v-else :size="18" /></button>
              </div>
              <p id="register-confirm-error" class="field-error">{{ touched.registerConfirm ? registerErrors.confirm : '' }}</p>
            </div>
          </div>

          <p v-if="formError" class="error-banner" role="alert"><LockKeyhole :size="17" /> {{ formError }}</p>
          <button class="btn btn-primary submit-button" type="submit" :disabled="busy">
            {{ busy ? '正在创建…' : '创建账号' }} <ArrowRight v-if="!busy" :size="18" aria-hidden="true" />
          </button>
        </form>
      </div>
    </section>
  </main>
</template>

<style scoped>
.auth-page {
  position: relative;
  display: grid;
  min-height: 100svh;
  place-items: center;
  overflow: hidden auto;
  padding: 28px;
}
.cloud-scene { position: fixed; inset: 0; overflow: hidden; pointer-events: none; }

/* ── Generated pop-art sticker decorations ─────────────────────── */
.scene-sun {
  position: absolute;
  top: -6vh;
  right: -3vw;
  width: clamp(180px, 26vw, 400px);
  opacity: .82;
  filter: drop-shadow(0 0 48px rgb(245 200 60 / 32%)) drop-shadow(6px 8px 8px rgb(0 0 0 / 32%));
  animation: drift 9s ease-in-out infinite;
  pointer-events: none;
}
.scene-cloud {
  position: absolute;
  opacity: .62;
  filter: drop-shadow(3px 5px 6px rgb(0 0 0 / 35%));
  pointer-events: none;
}
.scene-cloud.c1 {
  bottom: -3vh;
  left: -5vw;
  width: clamp(160px, 22vw, 340px);
  transform: rotate(6deg);
  animation: drift 7.4s ease-in-out infinite;
  animation-delay: -2.8s;
}
.scene-cloud.c2 {
  top: 18vh;
  left: 2%;
  width: clamp(90px, 12vw, 180px);
  transform: rotate(-7deg) scaleX(-1);
  animation: drift 6.6s ease-in-out infinite;
  animation-delay: -5s;
  opacity: .42;
}
.auth-sticker { position: fixed; z-index: 0; width: 100px; opacity: .7; filter: drop-shadow(4px 6px 5px rgb(16 16 16 / 35%)); pointer-events: none; }
.auth-sticker.camera { right: 3%; top: 10%; transform: rotate(12deg); }
.auth-sticker.flower { bottom: 5%; left: 3%; width: 74px; transform: rotate(-12deg); }
.auth-shell {
  position: relative;
  z-index: 1;
  display: grid;
  width: min(100%, 980px);
  grid-template-columns: minmax(300px, .86fr) minmax(420px, 1.14fr);
  overflow: hidden;
  color: var(--cloud);
  border: 3px solid var(--pop-black);
  border-radius: 8px;
  background: rgb(37 18 13 / 84%);
  box-shadow: 9px 11px 0 var(--pop-black), 0 35px 90px rgb(16 8 5 / 48%);
  backdrop-filter: blur(22px) saturate(145%);
}
.auth-story {
  position: relative;
  display: flex;
  min-height: 610px;
  flex-direction: column;
  padding: 32px;
  background:
    linear-gradient(150deg, var(--pop-black) 0 52%, var(--dark-roast) 52% 78%, var(--coffee) 78%);
}
.story-copy { margin: auto 0; }
.story-copy h1 { margin: 8px 0 16px; font-family: var(--font-rounded); font-size: clamp(38px, 5vw, 60px); line-height: 1.15; }
.story-copy em { color: var(--pop-yellow); font-family: var(--font-display); }
.story-copy > p:last-child { max-width: 300px; color: rgb(253 246 236 / 76%); font-size: 13px; }
.privacy-note { display: flex; align-items: flex-start; gap: 9px; color: var(--pop-black); font-size: 11px; font-weight: 700; }
.privacy-note svg { flex: 0 0 auto; }
.auth-form-wrap { display: flex; flex-direction: column; padding: clamp(24px, 4vw, 42px); }
.mode-tabs { display: grid; grid-template-columns: 1fr 1fr; gap: 4px; margin-bottom: 28px; border-bottom: 1px solid var(--glass-stroke); }
.mode-tabs button { position: relative; color: var(--mist); border: 0; background: transparent; padding: 10px; font-weight: 800; cursor: pointer; }
.mode-tabs button::after { position: absolute; right: 0; bottom: -2px; left: 0; height: 4px; content: ""; background: var(--amber); transform: scaleX(0); transition: transform 180ms steps(4, end); }
.mode-tabs button[aria-selected="true"] { color: var(--cloud); }
.mode-tabs button[aria-selected="true"]::after { transform: scaleX(1); }
.form-heading { margin-bottom: 20px; }
.form-heading h2 { font-family: var(--font-display); font-size: 34px; font-style: italic; line-height: 1.2; }
form { display: grid; gap: 9px; }
.dark-field .input, .dark-field .select { color: var(--cloud); border-color: var(--glass-stroke); background: rgb(0 0 0 / 24%); }
.dark-field .input:focus, .dark-field .select:focus { border-color: var(--pop-yellow); background: rgb(0 0 0 / 38%); box-shadow: 0 0 0 4px rgb(255 212 0 / 12%); }
.dark-field .select option { color: var(--cloud); background: var(--canvas-deep); }
.dark-field .field-error { color: #ffb3c1; }
.password-field { position: relative; }
.password-field .input { padding-right: 44px; }
.password-field button { position: absolute; top: 1px; right: 1px; display: grid; width: 42px; height: 42px; place-items: center; color: var(--mist); border: 0; background: transparent; cursor: pointer; }
.form-options { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin: 0 0 7px; color: var(--mist); font-size: 12px; }
.form-options label { display: flex; align-items: center; gap: 7px; cursor: pointer; }
.form-options input { width: 16px; height: 16px; accent-color: var(--amber); }
.form-options a { color: var(--cloud-yellow); font-weight: 700; }
.submit-button { width: 100%; margin-top: 8px; }
.form-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 11px; }
.member-note { margin: -12px 0 8px; color: var(--cloud-yellow); font-size: 11px; }
@media (max-width: 760px) {
  .auth-page { display: block; padding: 12px; }
  .auth-shell { grid-template-columns: 1fr; margin: 0 auto; }
  .auth-story { min-height: 170px; padding: 21px; }
  .story-copy { margin: 26px 0 0; }
  .story-copy h1 { margin: 4px 0 0; font-size: 31px; }
  .story-copy > p:last-child, .privacy-note { display: none; }
  .auth-form-wrap { padding: 22px 18px 28px; }
}
@media (max-width: 510px) {
  .form-grid { grid-template-columns: 1fr; gap: 0; }
  .auth-sticker { display: none; }
}
</style>
