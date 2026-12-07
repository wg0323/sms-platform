<template>
  <span class="pill" :class="info.cls">{{ info.label }}</span>
</template>

<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{ value: string | number | null | undefined }>()

const labels: Record<string, { label: string; cls: string }> = {
  SUCCESS: { label: '成功', cls: 'pill-green' },
  ACCEPTED: { label: '已受理', cls: 'pill-blue' },
  PENDING: { label: '待发送', cls: 'pill-gray' },
  SENDING: { label: '发送中', cls: 'pill-blue' },
  FAILED: { label: '失败', cls: 'pill-red' },
  EXPIRED: { label: '已过期', cls: 'pill-gray' },
  REJECTED: { label: '已拒绝', cls: 'pill-amber' },
  VERIFY: { label: '验证码', cls: 'pill-blue' },
  NOTIFY: { label: '通知', cls: 'pill-gray' },
  MARKETING: { label: '营销', cls: 'pill-amber' },
  GLOBAL: { label: '全局', cls: 'pill-blue' },
  APP: { label: '指定应用', cls: 'pill-gray' },
  ALL: { label: '全部类型', cls: 'pill-gray' },
  REQUIRED: { label: '必须', cls: 'pill-blue' },
  OPTIONAL: { label: '可选', cls: 'pill-gray' },
  OFF: { label: '关闭', cls: 'pill-gray' },
  ALIYUN: { label: '阿里云', cls: 'pill-blue' },
  JUHE: { label: '聚合', cls: 'pill-amber' }
}

const info = computed(() => {
  const key = String(props.value ?? '')
  if (key === '1') {
    return { label: '正常', cls: 'pill-green' }
  }
  if (key === '0') {
    return { label: '停用', cls: 'pill-gray' }
  }
  return labels[key] ?? { label: key || '-', cls: 'pill-gray' }
})
</script>
