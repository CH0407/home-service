<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import PageHeader from '@/components/PageHeader.vue'
import { listDataDatasets, listDatasetRows, exportDataset } from '@/api/dataCenter'

/** 管理端数据查看与导出：按数据类型筛选、排序、分页、自定义列，并导出 Excel / CSV */
const datasets = ref([])
const activeCode = ref('')
const loadingMeta = ref(false)
const loading = ref(false)
const rows = ref([])
const total = ref(0)
const dateRange = ref([])

const query = reactive({
  keyword: '',
  status: '',
  page: 1,
  pageSize: 20,
  sortBy: '',
  sortOrder: '',
})

const activeDataset = computed(() => datasets.value.find((item) => item.code === activeCode.value) || null)
const statusOptions = computed(() => activeDataset.value?.statusOptions ?? [])
const visibleColumns = ref([])
let lastValidColumns = []

const visibleColumnDefs = computed(() => {
  const columns = activeDataset.value?.columns ?? []
  return columns.filter((column) => visibleColumns.value.includes(column.key))
})

const defaultSort = computed(() => {
  if (!activeDataset.value?.defaultSortBy) return {}
  return {
    prop: activeDataset.value.defaultSortBy,
    order: activeDataset.value.defaultSortOrder === 'ASC' ? 'ascending' : 'descending',
  }
})

const exporting = ref(false)
const exportFormat = ref('')
const exportPercent = ref(0)
const exportLoaded = ref(0)
const exportFileName = ref('')

function buildListParams() {
  return {
    keyword: query.keyword?.trim() || undefined,
    status: query.status || undefined,
    startDate: dateRange.value?.[0] || undefined,
    endDate: dateRange.value?.[1] || undefined,
    page: query.page,
    pageSize: query.pageSize,
    sortBy: query.sortBy || undefined,
    sortOrder: query.sortOrder || undefined,
  }
}

async function loadRows() {
  if (!activeCode.value) return
  loading.value = true
  try {
    const data = await listDatasetRows(activeCode.value, buildListParams())
    rows.value = data?.records ?? []
    total.value = Number(data?.total ?? 0)
  } catch {
    rows.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function initColumns() {
  const columns = activeDataset.value?.columns ?? []
  const keys = columns.map((column) => column.key)
  let saved = []
  try {
    const raw = localStorage.getItem(`hs.admin.data.columns.${activeCode.value}`)
    saved = raw ? JSON.parse(raw) : []
  } catch {
    saved = []
  }
  const valid = Array.isArray(saved) ? saved.filter((key) => keys.includes(key)) : []
  visibleColumns.value = valid.length ? valid : [...keys]
  lastValidColumns = [...visibleColumns.value]
}

function onColumnsChange(values) {
  if (!values || values.length === 0) {
    visibleColumns.value = [...lastValidColumns]
    ElMessage.warning('至少保留一列用于展示')
    return
  }
  visibleColumns.value = [...values]
  lastValidColumns = [...values]
  try {
    localStorage.setItem(`hs.admin.data.columns.${activeCode.value}`, JSON.stringify(lastValidColumns))
  } catch {
    // 本地存储不可用时忽略
  }
}

function restoreAllColumns() {
  const keys = (activeDataset.value?.columns ?? []).map((column) => column.key)
  visibleColumns.value = [...keys]
  lastValidColumns = [...keys]
  try {
    localStorage.removeItem(`hs.admin.data.columns.${activeCode.value}`)
  } catch {
    // ignore
  }
}

function selectDataset(code) {
  activeCode.value = code
  const dataset = activeDataset.value
  query.keyword = ''
  query.status = ''
  query.page = 1
  query.pageSize = 20
  query.sortBy = dataset?.defaultSortBy || ''
  query.sortOrder = dataset?.defaultSortOrder || ''
  dateRange.value = []
  initColumns()
  loadRows()
}

function search() {
  query.page = 1
  loadRows()
}

function resetFilters() {
  query.keyword = ''
  query.status = ''
  dateRange.value = []
  query.sortBy = activeDataset.value?.defaultSortBy || ''
  query.sortOrder = activeDataset.value?.defaultSortOrder || ''
  query.page = 1
  loadRows()
}

function handleSortChange({ prop, order }) {
  if (!prop || !order) {
    query.sortBy = activeDataset.value?.defaultSortBy || ''
    query.sortOrder = activeDataset.value?.defaultSortOrder || ''
  } else {
    query.sortBy = prop
    query.sortOrder = order === 'ascending' ? 'asc' : 'desc'
  }
  query.page = 1
  loadRows()
}

function handlePageChange(page) {
  query.page = page
  loadRows()
}

function handleSizeChange(size) {
  query.pageSize = size
  query.page = 1
  loadRows()
}

function columnWidth(column) {
  if (column.type === 'datetime') return 170
  if (column.type === 'date') return 120
  if (column.type === 'money' || column.type === 'number') return 120
  return 140
}

function timestampText() {
  const now = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${now.getFullYear()}${pad(now.getMonth() + 1)}${pad(now.getDate())}${pad(now.getHours())}${pad(now.getMinutes())}${pad(now.getSeconds())}`
}

function formatBytes(bytes) {
  if (!bytes) return '0 KB'
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(2)} MB`
}

function triggerDownload(blob, filename) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1500)
}

async function exportFile(format) {
  if (!activeDataset.value || exporting.value) return
  if (visibleColumnDefs.value.length === 0) {
    ElMessage.warning('请先选择需要导出的数据列')
    return
  }
  const dataset = activeDataset.value
  const extension = format === 'csv' ? 'csv' : 'xlsx'
  exporting.value = true
  exportFormat.value = format
  exportPercent.value = 5
  exportLoaded.value = 0
  exportFileName.value = `${dataset.name}_${timestampText()}.${extension}`

  const params = {
    ...buildListParams(),
    format,
    columns: visibleColumnDefs.value.map((column) => column.key).join(','),
  }
  delete params.page
  delete params.pageSize

  try {
    const result = await exportDataset(dataset.code, params, (progress) => {
      exportLoaded.value = progress.loaded
      if (progress.percent != null) {
        exportPercent.value = Math.max(exportPercent.value, progress.percent)
      }
    })
    exportPercent.value = 100
    const filename = result.filename
      || `${dataset.name}_${timestampText()}.${extension}`
    triggerDownload(result.blob, filename)
    const count = result.count || total.value
    ElMessage.success(`导出完成，共 ${count} 条，文件已开始下载`)
    await new Promise((resolve) => setTimeout(resolve, 350))
  } catch (error) {
    ElMessage.error(error?.message || '导出失败，请稍后重试')
  } finally {
    exporting.value = false
    exportFormat.value = ''
  }
}

async function loadDatasets() {
  loadingMeta.value = true
  try {
    datasets.value = await listDataDatasets()
    if (datasets.value.length > 0) {
      selectDataset(datasets.value[0].code)
    }
  } catch {
    datasets.value = []
  } finally {
    loadingMeta.value = false
  }
}

onMounted(loadDatasets)
</script>

<template>
  <div>
    <PageHeader
      title="数据查看与导出"
      description="按业务数据类型分类查看、筛选、排序与导出；仅管理员和超级管理员可访问，导出操作自动记录审计日志"
    />

    <el-card v-loading="loadingMeta" shadow="never" class="card dataset-card">
      <div class="dataset-head">
        <span class="dataset-head__label">数据类型</span>
        <span v-if="activeDataset" class="dataset-head__hint">{{ activeDataset.description }}</span>
      </div>
      <div class="dataset-list">
        <button
          v-for="dataset in datasets"
          :key="dataset.code"
          type="button"
          class="dataset-item"
          :class="{ 'is-active': dataset.code === activeCode }"
          @click="selectDataset(dataset.code)"
        >
          <span class="dataset-item__name">{{ dataset.name }}</span>
          <span class="dataset-item__code">{{ dataset.code }}</span>
        </button>
      </div>
    </el-card>

    <el-card v-if="activeDataset" shadow="never" class="card">
      <el-form :inline="true" class="filters" @submit.prevent="search">
        <el-form-item label="关键词">
          <el-input
            v-model="query.keyword"
            :placeholder="activeDataset.searchHint"
            clearable
            style="width: 240px"
            @keyup.enter="search"
          />
        </el-form-item>
        <el-form-item v-if="statusOptions.length > 0" label="状态">
          <el-select v-model="query.status" placeholder="全部" clearable style="width: 140px">
            <el-option
              v-for="option in statusOptions"
              :key="option.value"
              :label="option.label"
              :value="option.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item :label="activeDataset.timeLabel">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 240px"
          />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="search">查询</el-button>
          <el-button @click="resetFilters">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="toolbar">
        <div class="toolbar__summary">
          <span class="toolbar__title">{{ activeDataset.name }}</span>
          <span class="toolbar__meta">共 {{ total }} 条 · 单次最多导出 {{ activeDataset.maxExportRows }} 条</span>
        </div>
        <div class="toolbar__actions">
          <el-popover placement="bottom-end" :width="260" trigger="click">
            <template #reference>
              <el-button>自定义列</el-button>
            </template>
            <p class="column-pop__title">选择表格展示与导出的列</p>
            <el-checkbox-group
              :model-value="visibleColumns"
              class="column-pop__list"
              @change="onColumnsChange"
            >
              <el-checkbox
                v-for="column in activeDataset.columns"
                :key="column.key"
                :value="column.key"
              >
                {{ column.label }}
              </el-checkbox>
            </el-checkbox-group>
            <div class="column-pop__footer">
              <el-button link type="primary" @click="restoreAllColumns">恢复全部列</el-button>
            </div>
          </el-popover>
          <el-button
            type="primary"
            :loading="exporting && exportFormat === 'xlsx'"
            :disabled="exporting"
            @click="exportFile('xlsx')"
          >
            导出 Excel
          </el-button>
          <el-button
            :loading="exporting && exportFormat === 'csv'"
            :disabled="exporting"
            @click="exportFile('csv')"
          >
            导出 CSV
          </el-button>
        </div>
      </div>

      <el-table
        :key="`${activeCode}-${visibleColumns.join(',')}`"
        v-loading="loading"
        :data="rows"
        border
        :default-sort="defaultSort"
        @sort-change="handleSortChange"
      >
        <el-table-column
          v-for="column in visibleColumnDefs"
          :key="column.key"
          :prop="column.key"
          :label="column.label"
          :min-width="columnWidth(column)"
          :align="column.type === 'money' || column.type === 'number' ? 'right' : 'left'"
          :sortable="column.sortable ? 'custom' : false"
          show-overflow-tooltip
        />
        <template #empty>
          <span class="muted">暂无符合条件的数据</span>
        </template>
      </el-table>

      <div class="pager">
        <el-pagination
          layout="total, sizes, prev, pager, next"
          :total="total"
          :page-sizes="[10, 20, 50]"
          :page-size="query.pageSize"
          :current-page="query.page"
          @size-change="handleSizeChange"
          @current-change="handlePageChange"
        />
      </div>
    </el-card>

    <el-dialog
      :model-value="exporting"
      title="正在导出数据"
      width="440px"
      :close-on-click-modal="false"
      :show-close="false"
      append-to-body
    >
      <p class="export-tip">正在生成 {{ exportFileName }}，请勿关闭页面</p>
      <el-progress :percentage="exportPercent" :stroke-width="10" />
      <p class="export-meta">已接收 {{ formatBytes(exportLoaded) }} · 导出完成后将自动开始下载</p>
    </el-dialog>
  </div>
</template>

<style scoped>
.card {
  border-radius: 14px;
  border: 1px solid #e5e7eb;
}

.card + .card {
  margin-top: 16px;
}

.dataset-card {
  margin-bottom: 16px;
}

.dataset-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.dataset-head__label {
  font-size: 13px;
  font-weight: 700;
  color: var(--hs-text);
}

.dataset-head__hint {
  font-size: 12px;
  color: var(--hs-text-muted);
}

.dataset-list {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.dataset-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 8px 12px;
  border-radius: 10px;
  border: 1px solid var(--hs-line);
  background: #fff;
  color: var(--hs-text-2);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.dataset-item:hover {
  border-color: #cbd5e1;
  background: #f8fafc;
}

.dataset-item.is-active {
  border-color: #f59e0b;
  background: var(--hs-amber-50);
  color: #b45309;
  font-weight: 600;
}

.dataset-item__code {
  font-size: 11px;
  color: #94a3b8;
}

.dataset-item.is-active .dataset-item__code {
  color: #d97706;
}

.filters {
  margin-bottom: 4px;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 0 14px;
  flex-wrap: wrap;
}

.toolbar__summary {
  display: flex;
  align-items: baseline;
  gap: 10px;
  flex-wrap: wrap;
}

.toolbar__title {
  font-size: 15px;
  font-weight: 700;
  color: var(--hs-text);
}

.toolbar__meta {
  font-size: 12px;
  color: var(--hs-text-muted);
}

.toolbar__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.column-pop__title {
  margin: 0 0 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--hs-text-2);
}

.column-pop__list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-height: 300px;
  overflow-y: auto;
}

.column-pop__footer {
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px dashed var(--hs-line);
}

.pager {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

.export-tip {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--hs-text-2);
  word-break: break-all;
}

.export-meta {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--hs-text-muted);
}
</style>
