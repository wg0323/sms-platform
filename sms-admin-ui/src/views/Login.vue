<template>
  <div class="login">
    <aside class="login-aside">
      <div class="brand-row">
        <div class="logo">
          <svg viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="1.8">
            <path d="M4 12c3-6 5 6 8 0s5 6 8 0" />
          </svg>
        </div>
        <div>
          <div class="brand-name">短信平台</div>
          <div class="brand-sub">SIGNAL CONSOLE</div>
        </div>
      </div>
      <div class="login-copy">
        <h1>让每一条消息，<br />都有<em>回响</em>。</h1>
        <p>通道、模板、频控与回执在一处收口。看得见每一次发送的去向，也守得住每一条短信的成本与边界。</p>
      </div>
      <div class="login-metrics">
        <div><b>99.9%</b><span>受理可用性</span></div>
        <div><b>50 /s</b><span>峰值吞吐</span></div>
        <div><b>2</b><span>通道热备</span></div>
      </div>
    </aside>

    <main class="login-main">
      <div class="login-card">
        <h2>欢迎回来</h2>
        <p class="hint">使用管理员账号进入控制台</p>
        <el-form :model="form" label-position="top" @submit.prevent>
          <el-form-item label="用户名">
            <el-input v-model="form.username" autocomplete="username" placeholder="请输入用户名" />
          </el-form-item>
          <el-form-item label="密码">
            <el-input v-model="form.password" type="password" show-password
                      autocomplete="current-password" placeholder="请输入密码" />
          </el-form-item>
          <el-button type="primary" :loading="loading" @click="submit">进入控制台</el-button>
        </el-form>
        <div class="login-foot"><span>仅限授权人员访问</span><span>v1.0 · 内网</span></div>
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '../api'

const router = useRouter()
const form = reactive({ username: '', password: '' })
const loading = ref(false)

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    await authApi.login(form.username, form.password)
    router.push('/stats')
  } catch {
    // 错误提示由响应拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>
