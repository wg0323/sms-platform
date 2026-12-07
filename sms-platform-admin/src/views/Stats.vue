<template>
  <div>
    <div class="toolbar">
      <span>应用：</span>
      <el-select v-model="appId" clearable placeholder="全部应用" filterable style="width: 200px">
        <el-option v-for="a in apps" :key="a.id" :label="a.appName" :value="a.id" />
      </el-select>
      <el-button type="primary" @click="load">查询</el-button>
    </div>

    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">发送总量</div>
        <div class="stat-value">{{ totals.total }}</div>
        <div class="stat-foot"><span class="chip chip-up">近 7 天</span><span>全部应用</span></div>
      </div>
      <div class="stat-card">
        <div class="stat-label">成功</div>
        <div class="stat-value">{{ totals.success }}</div>
        <div class="stat-foot"><span class="chip chip-up">已送达</span><span>含厂商回执</span></div>
      </div>
      <div class="stat-card">
        <div class="stat-label">失败</div>
        <div class="stat-value">{{ totals.failed }}</div>
        <div class="stat-foot"><span class="chip chip-neutral">需关注</span><span>通道与号码</span></div>
      </div>
      <div class="stat-card">
        <div class="stat-label">成功率</div>
        <div class="stat-value">{{ totals.rate }}%</div>
        <div class="stat-foot"><span class="chip chip-up">实时口径</span><span>成功后 / 总量</span></div>
      </div>
    </div>

    <div class="panel">
      <div class="panel-head">
        <div><div class="panel-title">发送趋势</div><div class="panel-sub">按天统计总量、成功与失败</div></div>
      </div>
      <div class="chart-wrap">
        <div ref="chartRef" class="chart"></div>
        <div v-if="totals.total === 0" class="chart-empty">暂无数据</div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import { statsOverview, statsTrend } from '../api/stats'
import { listAppOptions } from '../api/app'

const apps = ref<any[]>([])
const appId = ref('')
const chartRef = ref<HTMLDivElement>()
const totals = reactive({ total: 0, success: 0, failed: 0, rate: 0 })
let chart: echarts.ECharts | undefined

async function loadApps() {
  const body: any = await listAppOptions()
  apps.value = body.data?.list ?? []
}

async function load() {
  const params: any = {}
  if (appId.value) params.appId = appId.value
  const overview: any = await statsOverview(params)
  const rows: any[] = overview.data ?? []
  totals.total = rows.reduce((sum, r) => sum + r.total, 0)
  totals.success = rows.reduce((sum, r) => sum + r.success, 0)
  totals.failed = rows.reduce((sum, r) => sum + r.failed, 0)
  totals.rate = totals.total === 0 ? 0 : Math.round((totals.success * 1000) / totals.total) / 10

  const trend: any = await statsTrend(params)
  render(trend.data ?? [])
}

function render(points: any[]) {
  if (!chartRef.value) {
    return
  }
  if (!chart) {
    chart = echarts.init(chartRef.value)
  }
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['总量', '成功', '失败'] },
    xAxis: { type: 'category', data: points.map((p) => p.date) },
    yAxis: { type: 'value' },
    series: [
      { name: '总量', type: 'line', smooth: true, data: points.map((p) => p.total) },
      { name: '成功', type: 'line', smooth: true, data: points.map((p) => p.success) },
      { name: '失败', type: 'line', smooth: true, data: points.map((p) => p.failed) }
    ]
  })
}

function onResize() {
  chart?.resize()
}

onMounted(() => {
  loadApps()
  load()
  window.addEventListener('resize', onResize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  chart?.dispose()
})
</script>
