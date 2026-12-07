<template>
  <div>
    <div class="section-head">
      <div class="toolbar" style="margin:0">
        <el-button @click="reload">刷新</el-button>
        <el-button type="primary" @click="openAdd">＋ 新增号码</el-button>
      </div>
    </div>
    <CrudPage ref="crud" :fetcher="pageBlacklist" :columns="columns" :action-width="110">
      <template #cell="{ row, col }">
        <StatusBadge v-if="col.prop === 'scope' || col.prop === 'typeScope'" :value="row[col.prop]" />
        <span v-else-if="col.prop === 'phoneHashPrefix'" class="mono">{{ row[col.prop] }}</span>
        <span v-else-if="col.prop === 'expiresAt'" class="muted">{{ row[col.prop] ? row[col.prop].replace('T', ' ') : '永久' }}</span>
        <template v-else>{{ row[col.prop] }}</template>
      </template>
      <template #row-actions="{ row }">
        <el-button link type="danger" @click="remove(row)">删除</el-button>
      </template>
    </CrudPage>

    <el-dialog v-model="dialog" title="新增黑名单" width="560px">
      <el-form :model="form" label-width="100px">
        <el-form-item label="范围">
          <el-select v-model="form.scope">
            <el-option label="全局" value="GLOBAL" />
            <el-option label="指定应用" value="APP" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="form.scope === 'APP'" label="应用">
          <el-select v-model="form.appId" placeholder="选择应用" filterable>
            <el-option v-for="a in apps" :key="a.id" :label="a.appName" :value="a.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="类型范围">
          <el-select v-model="form.typeScope">
            <el-option label="全部类型" value="ALL" />
            <el-option label="仅营销" value="MARKETING" />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号"><el-input v-model="form.phone" maxlength="11" /></el-form-item>
        <el-form-item label="原因"><el-input v-model="form.reason" /></el-form-item>
        <el-form-item label="过期时间">
          <el-date-picker v-model="form.expiresAt" type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss" placeholder="留空为永久" />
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
import CrudPage from '../components/CrudPage.vue'
import StatusBadge from '../components/StatusBadge.vue'
import { createBlacklist, deleteBlacklist, pageBlacklist } from '../api/blacklist'
import { listAppOptions } from '../api/app'

const columns = [
  { prop: 'id', label: 'ID', width: 70 },
  { prop: 'scope', label: '范围', width: 100 },
  { prop: 'appId', label: '应用 ID', width: 100 },
  { prop: 'typeScope', label: '类型范围', width: 110 },
  { prop: 'phoneHashPrefix', label: '号码指纹', width: 130 },
  { prop: 'reason', label: '原因' },
  { prop: 'expiresAt', label: '过期时间', width: 180 }
]

const crud = ref<any>(null)
const dialog = ref(false)
const apps = ref<any[]>([])
const form = reactive<any>({
  scope: 'GLOBAL',
  appId: null,
  typeScope: 'ALL',
  phone: '',
  reason: '',
  expiresAt: null
})

function openAdd() {
  Object.assign(form, { scope: 'GLOBAL', appId: null, typeScope: 'ALL', phone: '', reason: '', expiresAt: null })
  dialog.value = true
}

async function save() {
  if (!form.phone) {
    ElMessage.warning('请填写手机号')
    return
  }
  if (form.scope === 'APP' && !form.appId) {
    ElMessage.warning('请选择应用')
    return
  }
  await createBlacklist({
    scope: form.scope,
    appId: form.scope === 'APP' ? form.appId : null,
    typeScope: form.typeScope,
    phone: form.phone,
    reason: form.reason,
    expiresAt: form.expiresAt
  })
  ElMessage.success('已保存')
  dialog.value = false
  reload()
}

async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除黑名单记录 #${row.id}？`, '提示', { type: 'warning' })
  await deleteBlacklist(row.id)
  ElMessage.success('已删除')
  reload()
}

function reload() {
  crud.value?.load()
}

async function loadApps() {
  const body: any = await listAppOptions()
  apps.value = body.data?.list ?? []
}

onMounted(loadApps)
</script>
