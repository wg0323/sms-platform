import { createRouter, createWebHashHistory } from 'vue-router'
import { authApi } from './api'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/login', component: () => import('./views/Login.vue') },
    { path: '/apps', component: () => import('./views/Apps.vue') },
    { path: '/templates', component: () => import('./views/Templates.vue') },
    { path: '/channels', component: () => import('./views/Channels.vue') },
    { path: '/blacklist', component: () => import('./views/Blacklist.vue') },
    { path: '/records', component: () => import('./views/Records.vue') },
    { path: '/stats', component: () => import('./views/Stats.vue') },
    { path: '/', redirect: '/stats' }
  ]
})

router.beforeEach(async (to) => {
  if (to.path === '/login') {
    return true
  }
  try {
    await authApi.me()
    return true
  } catch {
    return '/login'
  }
})

export default router
