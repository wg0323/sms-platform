<template>
  <el-card class="data-panel">
    <el-table :data="rows" v-loading="loading" :row-class-name="rowClass">
      <el-table-column v-for="col in columns" :key="col.prop" :prop="col.prop"
        :label="col.label" :width="col.width">
        <template #default="{ row }">
          <slot name="cell" :row="row" :col="col">{{ row[col.prop] }}</slot>
        </template>
      </el-table-column>
      <el-table-column label="操作" :width="actionWidth">
        <template #default="{ row }">
          <el-button link type="primary" @click="$emit('edit', row)">编辑</el-button>
          <slot name="row-actions" :row="row" />
        </template>
      </el-table-column>
    </el-table>
    <el-pagination
      background
      layout="total, prev, pager, next"
      :total="total"
      :page-size="size"
      v-model:current-page="page"
      @current-change="fetchRows"
      class="pager"
    />
  </el-card>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'

const props = defineProps<{
  fetcher: (params: { page: number; size: number }) => Promise<any>
  columns: { prop: string; label: string; width?: number }[]
  size?: number
  actionWidth?: number
  rowClass?: (data: { row: any; rowIndex: number }) => string
}>()

defineEmits<{ (event: 'edit', row: any): void }>()

const rows = ref<any[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(props.size ?? 20)
const actionWidth = ref(props.actionWidth ?? 200)
const loading = ref(false)

async function fetchRows() {
  loading.value = true
  try {
    const body: any = await props.fetcher({ page: page.value, size: size.value })
    rows.value = body.data?.list ?? body.data ?? []
    total.value = body.data?.total ?? rows.value.length
  } finally {
    loading.value = false
  }
}

onMounted(fetchRows)
defineExpose({ load: fetchRows })
</script>

<style scoped>
.pager {
  justify-content: flex-end;
}
</style>
