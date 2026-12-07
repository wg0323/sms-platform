<template>
  <div>
    <div class="section-head">
      <div class="toolbar" style="margin:0">
        <span class="muted">应用</span>
        <el-select v-model="appId" placeholder="选择应用" filterable style="width: 200px" @change="load">
          <el-option v-for="a in apps" :key="a.id" :label="a.appName" :value="a.id" />
        </el-select>
        <el-button type="primary" @click="openCreate">＋ 新建模板</el-button>
      </div>
    </div>

    <el-card class="data-panel">
      <el-table :data="rows" v-loading="loading">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="name" label="名称" width="200" />
        <el-table-column label="类型" width="120">
          <template #default="{ row }"><StatusBadge :value="row.type" /></template>
        </el-table-column>
        <el-table-column prop="content" label="内容" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }"><StatusBadge :value="row.status" /></template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" @click="openBind(row)">绑定通道</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="createDialog" title="新建模板" width="560px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="类型">
          <el-select v-model="form.type">
            <el-option label="验证码" value="VERIFY" />
            <el-option label="通知" value="NOTIFY" />
            <el-option label="营销" value="MARKETING" />
          </el-select>
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="form.content" type="textarea" :rows="3" placeholder="验证码{code}，5分钟有效" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialog = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="bindDialog" title="绑定厂商模板" width="560px">
      <el-form :model="bindForm" label-width="140px">
        <el-form-item label="通道">
          <el-select v-model="bindForm.channelId" placeholder="选择通道" filterable>
            <el-option v-for="c in channels" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="厂商模板 ID"><el-input v-model="bindForm.providerTemplateId" /></el-form-item>
        <el-form-item label="签名"><el-input v-model="bindForm.signName" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bindDialog = false">取消</el-button>
        <el-button type="primary" @click="bind">绑定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import StatusBadge from '../components/StatusBadge.vue'
import { bindTemplateChannels, createTemplate, listTemplates } from '../api/template'
import { listAppOptions } from '../api/app'
import { listChannels } from '../api/channel'

const apps = ref<any[]>([])
const channels = ref<any[]>([])
const appId = ref('')
const rows = ref<any[]>([])
const loading = ref(false)
const createDialog = ref(false)
const bindDialog = ref(false)
const bindingTemplateId = ref<number | null>(null)
const form = reactive({ name: '', type: 'VERIFY', content: '' })
const bindForm = reactive({ channelId: '', providerTemplateId: '', signName: '' })

async function loadApps() {
  const body: any = await listAppOptions()
  apps.value = body.data?.list ?? []
  if (apps.value.length) {
    appId.value = apps.value[0].id
    await load()
  }
}

async function loadChannels() {
  if (channels.value.length) {
    return
  }
  const body: any = await listChannels()
  channels.value = body.data ?? []
}

async function load() {
  if (!appId.value) {
    rows.value = []
    return
  }
  loading.value = true
  try {
    const body: any = await listTemplates(appId.value)
    rows.value = body.data ?? []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  if (!appId.value) {
    ElMessage.warning('请先选择应用')
    return
  }
  Object.assign(form, { name: '', type: 'VERIFY', content: '' })
  createDialog.value = true
}

async function save() {
  if (!form.name || !form.content) {
    ElMessage.warning('请填写名称和内容')
    return
  }
  await createTemplate({ appId: appId.value, ...form })
  ElMessage.success('已创建')
  createDialog.value = false
  load()
}

function openBind(row: any) {
  bindingTemplateId.value = row.id
  Object.assign(bindForm, { channelId: '', providerTemplateId: '', signName: '' })
  bindDialog.value = true
  loadChannels()
}

async function bind() {
  if (!bindForm.channelId) {
    ElMessage.warning('请选择通道')
    return
  }
  await bindTemplateChannels(bindingTemplateId.value as number, bindForm)
  ElMessage.success('已绑定')
  bindDialog.value = false
}

onMounted(loadApps)
</script>
