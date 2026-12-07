<template>
  <div>
    <div class="section-head">
      <div class="toolbar" style="margin:0">
        <el-button @click="reload">刷新</el-button>
        <el-button type="primary" @click="openCreate">＋ 新建应用</el-button>
      </div>
    </div>
    <CrudPage ref="crud" :fetcher="fetchApps" :columns="columns" :action-width="300"
      :row-class-name="rowClass" @edit="openEdit">
      <template #cell="{ row, col }">
        <StatusBadge v-if="col.prop === 'status' || col.prop === 'captchaMode'" :value="row[col.prop]" />
        <span v-else-if="col.prop === 'appKey'" class="mono">{{ row[col.prop] }}</span>
        <template v-else>{{ row[col.prop] }}</template>
      </template>
      <template #row-actions="{ row }">
        <el-button link type="warning" @click="toggleStatus(row)">
          {{ row.status === 1 ? '停用' : '启用' }}
        </el-button>
        <el-button link type="warning" @click="resetSecret(row)">重置密钥</el-button>
        <el-button link type="danger" @click="removeApp(row)">删除</el-button>
      </template>
    </CrudPage>

    <el-dialog v-model="dialog" :title="editingId ? '编辑应用' : '新建应用'" width="600px" top="5vh" class="apps-dialog">
      <el-form :model="form" label-position="top">
        <el-form-item label="名称"><el-input v-model="form.appName" /></el-form-item>
        <el-form-item label="验证码模式">
          <el-select v-model="form.captchaMode" popper-class="mode-popper">
            <el-option v-for="m in CAPTCHA_MODES" :key="m.value" :label="m.label" :value="m.value">
              <span class="opt-title">{{ m.label }}</span>
              <span class="opt-tip">{{ m.tip }}</span>
            </el-option>
          </el-select>
          <div class="field-tip">{{ captchaModeTip }}</div>
        </el-form-item>
        <div class="form-grid">
          <el-form-item label="QPS 上限"><el-input-number v-model="form.qpsLimit" :min="1" /></el-form-item>
          <el-form-item label="回调地址"><el-input v-model="form.callbackUrl" /></el-form-item>
        </div>
        <div class="form-grid">
          <el-form-item label="验证码日配额">
            <el-input-number v-model="form.quotaVerifyDaily" :min="0" />
          </el-form-item>
          <el-form-item label="通知日配额">
            <el-input-number v-model="form.quotaNotifyDaily" :min="0" />
          </el-form-item>
        </div>
        <el-form-item label="营销日配额">
          <el-input-number v-model="form.quotaMarketingDaily" :min="0" />
        </el-form-item>
        <el-form-item label="IP 白名单">
          <el-input-tag v-model="form.allowedIps" tag-type="primary" placeholder="输入 IP 后按回车添加，如 10.0.0.1" />
          <div class="field-tip">留空表示不限制来源 IP；仅支持精确 IP，不支持 10.0.0.0/24 这类网段</div>
        </el-form-item>
        <el-form-item label="路由策略">
          <el-select v-model="form.routeChannelIds" multiple filterable
            placeholder="选择优先通道" @visible-change="loadChannels">
            <el-option v-for="ch in channels" :key="ch.id" :label="ch.name" :value="ch.id" />
            <template #tag="{ data, deleteTag }">
              <el-tag v-for="(item, i) in data" :key="item.value" closable class="route-tag"
                @close="deleteTag($event, item)">
                <b class="route-seq">{{ i + 1 }}</b>{{ item.currentLabel }}
              </el-tag>
            </template>
          </el-select>
          <div class="field-tip">按选择顺序优先尝试；未选中的通道按全局优先级兜底，留空表示全部按全局优先级。仅对与模板已绑定的通道生效</div>
        </el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="secretDialog" title="应用密钥（仅展示一次）" width="560px">
      <p>appKey：<b>{{ secret.appKey }}</b></p>
      <p>appSecret：<b>{{ secret.appSecret }}</b></p>
      <template #footer>
        <el-button type="primary" @click="secretDialog = false">已保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import CrudPage from '../components/CrudPage.vue'
import StatusBadge from '../components/StatusBadge.vue'
import {
  createApp,
  deleteApp,
  pageApps,
  resetAppSecret,
  updateApp,
  updateAppStatus
} from '../api/app'
import { listChannels } from '../api/channel'

function fetchApps(params: { page: number; size: number }) {
  return pageApps(params.page, params.size)
}

const columns = [
  { prop: 'id', label: 'ID', width: 80 },
  { prop: 'appName', label: '名称' },
  { prop: 'appKey', label: 'appKey' },
  { prop: 'captchaMode', label: '验证码模式', width: 140 },
  { prop: 'qpsLimit', label: 'QPS', width: 100 },
  { prop: 'status', label: '状态', width: 100 }
]

const CAPTCHA_MODES = [
  { value: 'REQUIRED', label: '必须校验', tip: '验证码类消息必须通过人机校验' },
  { value: 'OPTIONAL', label: '可选', tip: '验证码类消息校验，通知 / 营销类型携带令牌时校验' },
  { value: 'OFF', label: '关闭', tip: '发送时不做任何校验' }
]

const crud = ref<any>(null)
const dialog = ref(false)
const editingId = ref<number | null>(null)
const secretDialog = ref(false)
const channels = ref<any[]>([])
const secret = reactive<{ appKey: string; appSecret: string }>({ appKey: '', appSecret: '' })

const emptyForm = () => ({
  appName: '',
  routeChannelIds: [] as string[],
  quotaVerifyDaily: 30000,
  quotaNotifyDaily: 30000,
  quotaMarketingDaily: 10000,
  qpsLimit: 50,
  captchaMode: 'OPTIONAL',
  callbackUrl: '',
  allowedIps: [] as string[],
  remark: ''
})
const form = reactive<any>(emptyForm())
const captchaModeTip = computed(
  () => CAPTCHA_MODES.find(m => m.value === form.captchaMode)?.tip ?? ''
)

function openCreate() {
  editingId.value = null
  Object.assign(form, emptyForm())
  dialog.value = true
  loadChannels()
}

function openEdit(row: any) {
  editingId.value = row.id
  Object.assign(form, {
    appName: row.appName,
    routeChannelIds: parseRouteIds(row.routePolicy),
    quotaVerifyDaily: row.quotaVerifyDaily,
    quotaNotifyDaily: row.quotaNotifyDaily,
    quotaMarketingDaily: row.quotaMarketingDaily,
    qpsLimit: row.qpsLimit,
    captchaMode: row.captchaMode,
    callbackUrl: row.callbackUrl ?? '',
    allowedIps: parseAllowedIps(row.allowedIps),
    remark: row.remark ?? ''
  })
  dialog.value = true
  loadChannels()
}

async function save() {
  if (!form.appName) {
    ElMessage.warning('请填写名称')
    return
  }
  const payload = {
    appName: form.appName,
    routePolicy: form.routeChannelIds.length
      ? JSON.stringify([{ channelIds: form.routeChannelIds }])
      : '',
    quotaVerifyDaily: form.quotaVerifyDaily,
    quotaNotifyDaily: form.quotaNotifyDaily,
    quotaMarketingDaily: form.quotaMarketingDaily,
    qpsLimit: form.qpsLimit,
    captchaMode: form.captchaMode,
    callbackUrl: form.callbackUrl,
    allowedIps: form.allowedIps.length ? JSON.stringify(form.allowedIps) : '',
    remark: form.remark
  }
  if (editingId.value) {
    await updateApp(editingId.value, payload)
    ElMessage.success('已保存')
  } else {
    const body: any = await createApp(payload)
    secret.appKey = body.data.appKey
    secret.appSecret = body.data.appSecret
    secretDialog.value = true
  }
  dialog.value = false
  crud.value?.load()
}

async function resetSecret(row: any) {
  const body: any = await resetAppSecret(row.id)
  secret.appKey = body.data.appKey
  secret.appSecret = body.data.appSecret
  secretDialog.value = true
}

async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  const action = next === 1 ? '启用' : '停用'
  try {
    await ElMessageBox.confirm(
      next === 1
        ? `启用后应用「${row.appName}」恢复调用。`
        : `停用后应用「${row.appName}」的 appKey 立即失效，确定停用？`,
      `${action}应用`,
      { type: 'warning', confirmButtonText: action, cancelButtonText: '取消' }
    )
    await updateAppStatus(row.id, next)
    ElMessage.success(`已${action}`)
    crud.value?.load()
  } catch {
    // 用户取消或请求失败：错误提示由 http 拦截器统一处理
  }
}

async function removeApp(row: any) {
  try {
    await ElMessageBox.confirm(
      `确定删除应用「${row.appName}」？删除后 appKey 立即失效且不可恢复；已有模板或发送记录的应用会被拒绝，请改用停用。`,
      '删除应用',
      { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }
    )
    await deleteApp(row.id)
    ElMessage.success('已删除')
    crud.value?.load()
  } catch {
    // 用户取消或请求失败：错误提示由 http 拦截器统一处理
  }
}

function rowClass({ row }: { row: any }) {
  return row.status === 0 ? 'row-disabled' : ''
}

async function loadChannels() {
  if (channels.value.length) {
    return
  }
  const body: any = await listChannels()
  channels.value = body.data ?? []
}

function parseAllowedIps(value: string | null | undefined): string[] {
  if (!value) {
    return []
  }
  try {
    const parsed = JSON.parse(value)
    return Array.isArray(parsed) ? parsed.map(String) : []
  } catch {
    return []
  }
}

function parseRouteIds(value: string | null | undefined): string[] {
  if (!value) {
    return []
  }
  try {
    const parsed = JSON.parse(value)
    if (!Array.isArray(parsed)) {
      return []
    }
    return parsed
      .flatMap((rule: any) => (Array.isArray(rule?.channelIds) ? rule.channelIds : []))
      .map(String)
  } catch {
    return []
  }
}

function reload() {
  crud.value?.load()
}
</script>
