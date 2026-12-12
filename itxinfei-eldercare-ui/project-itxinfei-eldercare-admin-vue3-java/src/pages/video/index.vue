<!-- 视频监控设备管理页 -->
<template>
  <div class="min-h serveGrade bg-wt">
    <!-- 搜索区域 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="设备名称">
          <t-input v-model="pagination.deviceName" placeholder="请输入设备名称" clearable @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="安装位置">
          <t-input v-model="pagination.location" placeholder="请输入安装位置" clearable @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="平台类型">
          <t-select v-model="pagination.platform" placeholder="请选择平台" clearable class="wt-140">
            <t-option v-for="item in platformOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" @click="handleSearch">查询</t-button>
            <t-button theme="default" @click="handleReset">重置</t-button>
            <t-button theme="primary" variant="outline" @click="handleAdd">新增设备</t-button>
          </t-space>
        </t-form-item>
      </t-form>
    </div>
    <!-- 表格 -->
    <t-table
      :data="listData"
      :columns="columns"
      :loading="dataLoading"
      row-key="id"
      :pagination="pagination"
      @page-change="handlePageChange"
    >
      <template #onlineStatus="{ row }">
        <t-tag :theme="row.onlineStatus === 1 ? 'success' : 'default'" variant="light">
          {{ row.onlineStatus === 1 ? '在线' : '离线' }}
        </t-tag>
      </template>
      <template #status="{ row }">
        <t-tag :theme="row.status === 1 ? 'success' : 'default'" variant="light">
          {{ row.status === 1 ? '启用' : '停用' }}
        </t-tag>
      </template>
      <template #platform="{ row }">
        {{ platformText(row.platform) }}
      </template>
      <template #op="{ row }">
        <t-space>
          <t-link theme="primary" @click="handleEdit(row)">编辑</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
    </t-table>
    <!-- 新增/编辑弹窗 -->
    <t-dialog
      v-model:visible="dialogVisible"
      :header="dialogTitle"
      :footer="false"
      width="560px"
      :on-close="handleClose"
    >
      <t-form ref="formRef" :data="formData" :rules="rules" :label-width="90" @submit="onSubmit">
        <t-form-item label="设备名称" name="deviceName">
          <t-input v-model="formData.deviceName" placeholder="请输入设备名称" :maxlength="100" show-limit-number />
        </t-form-item>
        <t-form-item label="安装位置" name="location">
          <t-input v-model="formData.location" placeholder="请输入安装位置" :maxlength="100" />
        </t-form-item>
        <t-form-item label="平台类型" name="platform">
          <t-select v-model="formData.platform" placeholder="请选择平台类型" class="wt-200">
            <t-option v-for="item in platformOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="播放地址" name="streamUrl">
          <t-textarea
            v-model="formData.streamUrl"
            placeholder="请输入播放地址（HLS m3u8 / RTSP / 平台播放地址）"
            :maxlength="500"
            show-limit-number
            :autosize="{ minRows: 2, maxRows: 4 }"
          />
        </t-form-item>
        <t-form-item label="在线状态" name="onlineStatus">
          <t-radio-group v-model="formData.onlineStatus">
            <t-radio :value="1">在线</t-radio>
            <t-radio :value="0">离线</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item label="启用状态" name="status">
          <t-radio-group v-model="formData.status">
            <t-radio :value="1">启用</t-radio>
            <t-radio :value="0">停用</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
            <t-button theme="default" @click="handleClose">取消</t-button>
          </t-space>
        </t-form-item>
      </t-form>
    </t-dialog>
    <!-- 删除确认弹窗 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除视频设备【${deleteTitle}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    ></t-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  getVideoDevicePage,
  videoDeviceInsert,
  videoDeviceUpdate,
  videoDeviceDelete,
  videoDeviceDetail
} from '@/api/video'

// ------定义变量------
const listData = ref<any[]>([])
const dataLoading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const deleteVisible = ref(false)
const deleteId = ref<number | null>(null)
const deleteTitle = ref('')
const dialogTitle = ref('新增设备')
const formRef = ref<any>(null)
const pagination = ref<Object | any>({
  pageNum: 1,
  pageSize: 10,
  total: 0,
  deviceName: '',
  location: '',
  platform: ''
})
const formData = ref<Object | any>({
  id: undefined,
  deviceName: '',
  location: '',
  platform: 'hls',
  streamUrl: '',
  onlineStatus: 0,
  status: 1
})
const platformOptions = [
  { label: '未接入', value: 'none' },
  { label: 'HLS', value: 'hls' },
  { label: 'RTSP', value: 'rtsp' },
  { label: '萤石云', value: 'ezviz' }
]
const rules = {
  deviceName: [{ required: true, message: '请输入设备名称', trigger: 'blur' }]
}
const columns = [
  { colKey: 'id', title: 'ID', width: 80 },
  { colKey: 'deviceName', title: '设备名称', ellipsis: true },
  { colKey: 'location', title: '安装位置', ellipsis: true, width: 160 },
  { colKey: 'platform', title: '平台类型', width: 100, slot: 'platform' },
  { colKey: 'streamUrl', title: '播放地址', ellipsis: true, width: 220 },
  { colKey: 'onlineStatus', title: '在线状态', width: 90, slot: 'onlineStatus' },
  { colKey: 'status', title: '启用状态', width: 90, slot: 'status' },
  { colKey: 'createTime', title: '创建时间', width: 180 },
  { colKey: 'op', title: '操作', width: 120, slot: 'op', fixed: 'right' }
]

// ------定义方法------
// 平台类型文案
const platformText = (value: string) => {
  const item = platformOptions.find((it) => it.value === value)
  return item ? item.label : value || '-'
}

// 加载列表
const loadList = async () => {
  dataLoading.value = true
  try {
    const res: any = await getVideoDevicePage({
      pageNum: pagination.value.pageNum,
      pageSize: pagination.value.pageSize,
      deviceName: pagination.value.deviceName,
      location: pagination.value.location,
      platform: pagination.value.platform
    })
    const data = res?.data || {}
    listData.value = data?.records || []
    pagination.value.total = data?.total || 0
  } finally {
    dataLoading.value = false
  }
}

// 查询
const handleSearch = () => {
  pagination.value.pageNum = 1
  loadList()
}

// 重置
const handleReset = () => {
  pagination.value.deviceName = ''
  pagination.value.location = ''
  pagination.value.platform = ''
  handleSearch()
}

// 分页
const handlePageChange = (pageInfo: any) => {
  pagination.value.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.value.pageSize = pageInfo.pageSize || 10
  loadList()
}

// 新增
const handleAdd = () => {
  dialogTitle.value = '新增设备'
  formData.value = { id: undefined, deviceName: '', location: '', platform: 'hls', streamUrl: '', onlineStatus: 0, status: 1 }
  dialogVisible.value = true
}

// 编辑
const handleEdit = async (row: any) => {
  dialogTitle.value = '编辑设备'
  const res: any = await videoDeviceDetail(row.id)
  formData.value = res?.data || { ...row }
  dialogVisible.value = true
}

// 关闭弹窗
const handleClose = () => {
  dialogVisible.value = false
}

// 提交
const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    if (formData.value.id) {
      await videoDeviceUpdate(formData.value.id, formData.value)
    } else {
      await videoDeviceInsert(formData.value)
    }
    MessagePlugin.success('保存成功')
    dialogVisible.value = false
    loadList()
  } finally {
    saving.value = false
  }
}

// 删除确认
const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteTitle.value = row.deviceName
  deleteVisible.value = true
}

// 执行删除
const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  await videoDeviceDelete(deleteId.value)
  MessagePlugin.success('删除成功')
  deleteVisible.value = false
  loadList()
}

onMounted(() => {
  loadList()
})
</script>

<style scoped lang="less">
.search-box {
  padding: 16px 16px 0;
}

.wt-140 {
  width: 140px;
}

.wt-200 {
  width: 200px;
}
</style>
