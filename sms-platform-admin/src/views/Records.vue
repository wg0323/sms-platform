<template>
  <div>
    <el-card class="data-panel">
      <div class="panel-toolbar">
        <el-select v-model="filters.appId" clearable placeholder="全部应用" filterable style="width: 180px">
          <el-option v-for="a in apps" :key="a.id" :label="a.appName" :value="a.id" />
        </el-select>
        <el-select v-model="filters.status" clearable placeholder="状态" style="width: 150px">
          <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-date-picker v-model="filters.range" type="daterange"
          value-format="YYYY-MM-DD" start-placeholder="开始日期" end-placeholder="结束日期" />
        <el-button type="primary" @click="search">查询</el-button>
      </div>
      <el-table :data="rows" v-loading="loading">
        <el-table-column label="消息 ID" width="240">
          <template #default="{ row }"><span class="mono">{{ row.messageId }}</span></template>
        </el-table-column>
        <el-table-column prop="appId" label="应用" width="90" />
        <el-table-column label="类型" width="120">
          <template #default="{ row }"><StatusBadge :value="row.type" /></template>
        </el-table-column>
        <el-table-column prop="phoneMask" label="号码" width="140">
          <template #default="{ row }"><span class="mono">{{ row.phoneMask }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }"><StatusBadge :value="row.status" /></template>
        </el-table-column>
        <el-table-column prop="errorCode" label="错误码" width="140" />
        <el-table-column prop="errorMsg" label="错误信息" show-overflow-tooltip>
          <template #default="{ row }"><span class="muted">{{ row.errorMsg || '-' }}</span></template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="190">
          <template #default="{ row }">{{ row.createdAt ? row.createdAt.replace('T', ' ') : '' }}</template>
        </el-table-column>
      </el-table>
      <el-pagination background layout="total, prev, pager, next" :total="total"
        :page-size="size" v-model:current-page="page" @current-change="load" class="pager" />
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import StatusBadge from '../components/StatusBadge.vue'
import { pageRecords } from '../api/record'
import { listAppOptions } from '../api/app'

const statuses = [
  { value: 'PENDING', label: '待发送' },
  { value: 'SENDING', label: '发送中' },
  { value: 'ACCEPTED', label: '已受理' },
  { value: 'SUCCESS', label: '成功' },
  { value: 'FAILED', label: '失败' },
  { value: 'EXPIRED', label: '已过期' },
  { value: 'REJECTED', label: '已拒绝' }
]
const apps = ref<any[]>([])
const filters = reactive<any>({ appId: '', status: '', range: [] })
const rows = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const loading = ref(false)

async function loadApps() {
  const body: any = await listAppOptions()
  apps.value = body.data?.list ?? []
}

async function load() {
  loading.value = true
  try {
    const params: any = { page: page.value, size: size.value }
    if (filters.appId) params.appId = filters.appId
    if (filters.status) params.status = filters.status
    if (filters.range && filters.range.length === 2) {
      params.from = filters.range[0]
      params.to = filters.range[1]
    }
    const body: any = await pageRecords(params)
    rows.value = body.data?.list ?? []
    total.value = body.data?.total ?? 0
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

onMounted(() => {
  loadApps()
  load()
})
</script>

<style scoped>
.pager {
  margin-top: 12px;
  justify-content: flex-end;
}
</style>
