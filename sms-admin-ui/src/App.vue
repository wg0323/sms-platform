<template>
  <router-view v-if="isLogin" />
  <div v-else class="shell">
    <aside class="side">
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
      <nav class="nav" aria-label="主导航">
        <div class="nav-label">工作台</div>
        <button v-for="item in navItems" :key="item.path" class="nav-item"
                :class="{ active: route.path === item.path }" @click="router.push(item.path)">
          <svg viewBox="0 0 24 24"><path :d="item.icon" /></svg>
          {{ item.label }}
        </button>
      </nav>
      <div class="side-foot">
        <span class="pulse"></span>
        <div class="tiny">Redis / MySQL 正常<br /><span style="opacity:.65">服务运行中</span></div>
      </div>
    </aside>

    <div class="workspace">
      <header class="topbar">
        <div>
          <h1 class="page-title">{{ current[0] }}</h1>
          <p class="page-sub">{{ current[1] }}</p>
        </div>
        <div class="spacer"></div>
        <div class="avatar" title="admin">AD</div>
        <button class="icon-btn" title="退出登录" @click="logout">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8">
            <path d="M9 6H5v12h4M15 8l4 4-4 4M19 12H9" />
          </svg>
        </button>
      </header>
      <main class="page">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const isLogin = computed(() => route.path === '/login')

const navItems = [
  { path: '/apps', label: '应用', icon: 'M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z' },
  { path: '/templates', label: '模板', icon: 'M5 4h14v16H5zM8 8h8M8 12h8M8 16h5' },
  { path: '/channels', label: '通道', icon: 'M4 7h16M7 12h10M10 17h4' },
  { path: '/blacklist', label: '黑名单', icon: 'M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zM6 6l12 12' },
  { path: '/records', label: '发送记录', icon: 'M6 3h9l3 3v15H6zM9 11h6M9 15h6' },
  { path: '/stats', label: '用量统计', icon: 'M4 19V9M10 19V5M16 19v-7M22 19H2' }
]

const meta: Record<string, [string, string]> = {
  '/apps': ['应用', '管理接入方与发送配额'],
  '/templates': ['模板', '维护内容与厂商模板绑定'],
  '/channels': ['通道', '查看健康度、优先级与 QPS'],
  '/blacklist': ['黑名单', '两级名单拦截骚扰与退订号码'],
  '/records': ['发送记录', '追踪每条消息的最终去向'],
  '/stats': ['用量统计', '按应用与类型查看发送质量']
}

const current = computed<[string, string]>(() => meta[route.path] ?? ['短信平台', ''])

function logout() {
  router.push('/login')
}
</script>
