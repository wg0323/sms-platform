<template>
  <div>
    <div class="section-head">
      <div class="toolbar" style="margin:0">
        <el-button @click="load">刷新</el-button>
        <el-button type="primary" @click="openCreate">＋ 新建通道</el-button>
      </div>
    </div>

    <el-card class="data-panel">
      <el-table :data="rows" v-loading="loading" :row-class-name="rowClass">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="厂商" width="120">
          <template #default="{ row }"><StatusBadge :value="row.provider" /></template>
        </el-table-column>
        <el-table-column prop="name" label="名称" width="180" />
        <el-table-column label="支持类型" width="170">
          <template #default="{ row }">{{ (row.supportedTypes || []).map(typeText).join(' · ') }}</template>
        </el-table-column>
        <el-table-column prop="priority" label="优先级" width="100" />
        <el-table-column prop="qpsLimit" label="QPS" width="90" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusBadge :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="配置（脱敏）" show-overflow-tooltip>
          <template #default="{ row }"><span class="mono">{{ JSON.stringify(row.config) }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="190">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="warning" @click="toggleStatus(row)">
              {{ row.status === 1 ? '停用' : '启用' }}
            </el-button>
            <el-button link type="danger" @click="removeChannel(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialog" :title="editingId !== null ? '编辑通道' : '新建通道'" width="600px">
      <el-form :model="form" label-width="110px">
        <el-form-item label="厂商">
          <el-select v-model="form.provider" :disabled="editingId !== null">
            <el-option label="阿里云" value="ALIYUN" />
            <el-option label="聚合" value="JUHE" />
          </el-select>
          <div v-if="editingId" class="field-tip">厂商不可修改，更换厂商请新建通道</div>
        </el-form-item>
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="支持类型">
          <el-select v-model="form.supportedTypes" multiple>
            <el-option label="验证码" value="VERIFY" />
            <el-option label="通知" value="NOTIFY" />
            <el-option label="营销" value="MARKETING" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级"><el-input-number v-model="form.priority" :min="1" /></el-form-item>
        <el-form-item label="QPS 上限"><el-input-number v-model="form.qpsLimit" :min="1" /></el-form-item>
        <el-form-item label="配置 JSON">
          <el-input v-model="form.config" type="textarea" :rows="5"
            placeholder='{"accessKeyId":"ak","accessKeySecret":"sk"}' />
          <div v-if="editingId" class="field-tip">
            显示为 ****** 的项表示已配置，保存时保持原值；更换密钥请替换为真实值。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusBadge from '../components/StatusBadge.vue'
import { http } from '../api'

const rows = ref<any[]>([])
const TYPE_LABELS: Record<string, string> = { VERIFY: '验证码', NOTIFY: '通知', MARKETING: '营销' }

function typeText(type: string) {
  return TYPE_LABELS[type] ?? type
}

const loading = ref(false)
const dialog = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({
  provider: 'ALIYUN',
  name: '',
  supportedTypes: ['VERIFY'],
  priority: 100,
  qpsLimit: 50,
  config: '{"accessKeyId":"","accessKeySecret":""}'
})

async function load() {
  loading.value = true
  try {
    const body: any = await http.get('/admin/api/channels')
    rows.value = body.data ?? []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  Object.assign(form, {
    provider: 'ALIYUN',
    name: '',
    supportedTypes: ['VERIFY'],
    priority: 100,
    qpsLimit: 50,
    config: '{"accessKeyId":"","accessKeySecret":""}'
  })
  dialog.value = true
}

function openEdit(row: any) {
  editingId.value = row.id
  Object.assign(form, {
    provider: row.provider,
    name: row.name,
    supportedTypes: [...(row.supportedTypes ?? [])],
    priority: row.priority,
    qpsLimit: row.qpsLimit,
    config: JSON.stringify(row.config ?? {}, null, 2)
  })
  dialog.value = true
}

async function save() {
  if (!form.name) {
    ElMessage.warning('请填写名称')
    return
  }
  let config: any
  try {
    config = JSON.parse(form.config)
  } catch {
    ElMessage.error('配置必须是合法 JSON')
    return
  }
  const payload = {
    name: form.name,
    supportedTypes: form.supportedTypes,
    priority: form.priority,
    qpsLimit: form.qpsLimit,
    config
  }
  try {
    if (editingId.value) {
      await http.put(`/admin/api/channels/${editingId.value}`, payload)
      ElMessage.success('已保存')
    } else {
      await http.post('/admin/api/channels', { provider: form.provider, ...payload })
      ElMessage.success('已创建')
    }
    dialog.value = false
    load()
  } catch {
    // 错误提示由 http 拦截器统一处理
  }
}

async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  const action = next === 1 ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(
      next === 1
        ? `启用后路由恢复使用通道「${row.name}」。`
        : `停用后路由立即跳过通道「${row.name}」，确定停用？`,
      `${action}通道`,
      { type: 'warning', confirmButtonText: action, cancelButtonText: '取消' }
    )
    await http.put(`/admin/api/channels/${row.id}/status`, { status: next })
    ElMessage.success(`已${action}`)
    load()
  } catch {
    // 用户取消或请求失败：错误提示由 http 拦截器统一处理
  }
}

async function removeChannel(row: any) {
  try {
    await ElMessageBox.confirm(
      `确定删除通道「${row.name}」？已被模板绑定或产生发送记录的通道会被拒绝，请改用停用。`,
      '删除通道',
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
    )
    await http.delete(`/admin/api/channels/${row.id}`)
    ElMessage.success('已删除')
    load()
  } catch {
    // 用户取消或请求失败：错误提示由 http 拦截器统一处理
  }
}

function rowClass({ row }: { row: any }) {
  return row.status === 0 ? 'row-disabled' : ''
}

onMounted(load)
</script>
