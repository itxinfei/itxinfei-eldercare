<!-- 点餐记录管理页 -->
<template>
  <div class="min-h serveGrade bg-wt">
    <!-- 搜索区域 -->
    <div class="search-box">
      <t-form layout="inline" @submit.prevent="handleSearch">
        <t-form-item label="老人姓名">
          <t-input v-model="pagination.elderName" placeholder="请输入老人姓名" clearable @enter="handleSearch" />
        </t-form-item>
        <t-form-item label="餐次">
          <t-select v-model="pagination.mealTime" placeholder="请选择餐次" clearable class="wt-120">
            <t-option v-for="item in mealTimeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="状态">
          <t-select v-model="pagination.status" placeholder="请选择状态" clearable class="wt-120">
            <t-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" @click="handleSearch">查询</t-button>
            <t-button theme="default" @click="handleReset">重置</t-button>
            <t-button theme="primary" variant="outline" @click="handleAdd">新增点餐</t-button>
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
      <template #orderType="{ row }">
        {{ row.orderType === 1 ? '菜品' : '套餐' }}
      </template>
      <template #status="{ row }">
        <t-tag :theme="statusTheme(row.status)" variant="light">
          {{ statusText(row.status) }}
        </t-tag>
      </template>
      <template #op="{ row }">
        <t-space>
          <t-link theme="primary" @click="handleEdit(row)">状态</t-link>
          <t-link theme="danger" @click="handleDelete(row)">删除</t-link>
        </t-space>
      </template>
    </t-table>
    <!-- 新增/编辑弹窗 -->
    <t-dialog v-model:visible="dialogVisible" :header="dialogTitle" :footer="false" width="520px" :on-close="handleClose">
      <t-form ref="formRef" :data="formData" :rules="rules" :label-width="90" @submit="onSubmit">
        <t-form-item label="老人姓名" name="elderName">
          <t-input v-model="formData.elderName" placeholder="请输入老人姓名" :maxlength="50" />
        </t-form-item>
        <t-form-item label="餐次" name="mealTime">
          <t-select v-model="formData.mealTime" placeholder="请选择餐次" class="wt-160">
            <t-option v-for="item in mealTimeOptions" :key="item.value" :label="item.label" :value="item.value" />
          </t-select>
        </t-form-item>
        <t-form-item label="点餐类型" name="orderType">
          <t-radio-group v-model="formData.orderType" @change="handleOrderTypeChange">
            <t-radio :value="1">菜品</t-radio>
            <t-radio :value="2">套餐</t-radio>
          </t-radio-group>
        </t-form-item>
        <t-form-item v-if="formData.orderType === 1" label="选择菜品" name="dishId">
          <t-select
            v-model="formData.dishId"
            placeholder="请选择菜品"
            filterable
            :options="dishOptions"
            class="wt-280"
          ></t-select>
        </t-form-item>
        <t-form-item v-else label="选择套餐" name="packageId">
          <t-select
            v-model="formData.packageId"
            placeholder="请选择套餐"
            filterable
            :options="packageOptions"
            class="wt-280"
          ></t-select>
        </t-form-item>
        <t-form-item label="数量" name="quantity">
          <t-input-number v-model="formData.quantity" :min="1" :step="1" theme="column" placeholder="请输入数量" />
        </t-form-item>
        <t-form-item>
          <t-space>
            <t-button theme="primary" type="submit" :loading="saving">保存</t-button>
            <t-button theme="default" @click="handleClose">取消</t-button>
          </t-space>
        </t-form-item>
      </t-form>
    </t-dialog>
    <!-- 状态更新弹窗 -->
    <t-dialog v-model:visible="statusVisible" header="更新状态" :footer="false" width="360px" :on-close="handleStatusClose">
      <t-radio-group v-model="statusForm.status">
        <t-radio v-for="item in statusOptions" :key="item.value" :value="item.value">
          {{ item.label }}
        </t-radio>
      </t-radio-group>
      <div class="status-footer">
        <t-space>
          <t-button theme="primary" @click="handleStatusConfirm">确定</t-button>
          <t-button theme="default" @click="handleStatusClose">取消</t-button>
        </t-space>
      </div>
    </t-dialog>
    <!-- 删除确认弹窗 -->
    <t-dialog
      v-model:visible="deleteVisible"
      header="删除确认"
      :body="`确定删除点餐记录【${deleteTitle}】吗？`"
      :confirm-btn="{ theme: 'danger', content: '确定删除' }"
      @confirm="handleDeleteConfirm"
    ></t-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, computed } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  getDiningOrderPage,
  diningOrderInsert,
  diningOrderUpdateStatus,
  diningOrderDelete,
  getDishAllList,
  getMealPackageAllList
} from '@/api/dining'

// ------定义变量------
const listData = ref<any[]>([])
const dishList = ref<any[]>([])
const packageList = ref<any[]>([])
const dataLoading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const statusVisible = ref(false)
const deleteVisible = ref(false)
const deleteId = ref<number | null>(null)
const deleteTitle = ref('')
const currentId = ref<number | null>(null)
const dialogTitle = ref('新增点餐')
const formRef = ref<any>(null)
const pagination = ref<Object | any>({
  pageNum: 1,
  pageSize: 10,
  total: 0,
  elderName: '',
  mealTime: '',
  status: ''
})
const formData = ref<Object | any>({
  id: undefined,
  elderId: undefined,
  elderName: '',
  mealTime: '',
  orderType: 1,
  dishId: undefined,
  packageId: undefined,
  quantity: 1
})
const statusForm = ref<Object | any>({ status: 1 })
const mealTimeOptions = [
  { label: '早餐', value: '早' },
  { label: '午餐', value: '午' },
  { label: '晚餐', value: '晚' },
  { label: '加餐', value: '加餐' }
]
const statusOptions = [
  { label: '待确认', value: 0 },
  { label: '已确认', value: 1 },
  { label: '已完成', value: 2 },
  { label: '已取消', value: 3 }
]
const rules = {
  elderName: [{ required: true, message: '请输入老人姓名', trigger: 'blur' }],
  mealTime: [{ required: true, message: '请选择餐次', trigger: 'change' }],
  orderType: [{ required: true, message: '请选择点餐类型', trigger: 'change' }],
  quantity: [{ required: true, message: '请输入数量', trigger: 'blur' }]
}
const columns = [
  { colKey: 'orderNo', title: '点餐单号', ellipsis: true, width: 180 },
  { colKey: 'elderName', title: '老人姓名', width: 100 },
  { colKey: 'mealTime', title: '餐次', width: 80 },
  { colKey: 'orderType', title: '类型', width: 80, slot: 'orderType' },
  { colKey: 'quantity', title: '数量', width: 80 },
  { colKey: 'unitPrice', title: '单价(元)', width: 100 },
  { colKey: 'totalAmount', title: '金额(元)', width: 110 },
  { colKey: 'status', title: '状态', width: 90, slot: 'status' },
  { colKey: 'createTime', title: '创建时间', width: 180 },
  { colKey: 'op', title: '操作', width: 120, slot: 'op', fixed: 'right' }
]
const dishOptions = computed(() => {
  return dishList.value.map((item: any) => ({
    label: `${item.dishName}（${item.price}元）`,
    value: item.id
  }))
})
const packageOptions = computed(() => {
  return packageList.value.map((item: any) => ({
    label: `${item.packageName}（${item.price}元）`,
    value: item.id
  }))
})

// ------定义方法------
const loadOptions = async () => {
  const [dishRes, packageRes]: any[] = await Promise.all([getDishAllList(), getMealPackageAllList()])
  dishList.value = dishRes?.data || []
  packageList.value = packageRes?.data || []
}

const loadList = async () => {
  dataLoading.value = true
  try {
    const res: any = await getDiningOrderPage({
      pageNum: pagination.value.pageNum,
      pageSize: pagination.value.pageSize,
      elderName: pagination.value.elderName,
      mealTime: pagination.value.mealTime,
      status: pagination.value.status === '' ? undefined : pagination.value.status
    })
    const data = res?.data || {}
    listData.value = data?.records || []
    pagination.value.total = data?.total || 0
  } finally {
    dataLoading.value = false
  }
}

const handleSearch = () => {
  pagination.value.pageNum = 1
  loadList()
}

const handleReset = () => {
  pagination.value.elderName = ''
  pagination.value.mealTime = ''
  pagination.value.status = ''
  handleSearch()
}

const handlePageChange = (pageInfo: any) => {
  pagination.value.pageNum = pageInfo.current || pageInfo.pageNum || 1
  pagination.value.pageSize = pageInfo.pageSize || 10
  loadList()
}

const handleAdd = () => {
  dialogTitle.value = '新增点餐'
  formData.value = {
    id: undefined,
    elderId: undefined,
    elderName: '',
    mealTime: '',
    orderType: 1,
    dishId: undefined,
    packageId: undefined,
    quantity: 1
  }
  dialogVisible.value = true
}

const handleOrderTypeChange = () => {
  formData.value.dishId = undefined
  formData.value.packageId = undefined
}

const handleClose = () => {
  dialogVisible.value = false
}

const onSubmit = async () => {
  const validate = await formRef.value?.validate()
  if (validate !== true) {
    return
  }
  saving.value = true
  try {
    const params = { ...formData.value }
    if (params.orderType === 1) {
      delete params.packageId
    } else {
      delete params.dishId
    }
    if (params.id) {
      // 编辑场景仅支持新增，不提供整单修改接口，提示使用状态流转
      MessagePlugin.warning('点餐记录创建后请通过状态流转管理')
    } else {
      await diningOrderInsert(params)
      MessagePlugin.success('保存成功')
      dialogVisible.value = false
      loadList()
    }
  } finally {
    saving.value = false
  }
}

const handleEdit = (row: any) => {
  currentId.value = row.id
  statusForm.value = { status: row.status }
  statusVisible.value = true
}

const handleStatusClose = () => {
  statusVisible.value = false
}

const handleStatusConfirm = async () => {
  if (currentId.value == null) {
    return
  }
  await diningOrderUpdateStatus(currentId.value, statusForm.value.status)
  MessagePlugin.success('状态更新成功')
  statusVisible.value = false
  loadList()
}

const handleDelete = (row: any) => {
  deleteId.value = row.id
  deleteTitle.value = row.orderNo
  deleteVisible.value = true
}

const handleDeleteConfirm = async () => {
  if (deleteId.value == null) {
    return
  }
  await diningOrderDelete(deleteId.value)
  MessagePlugin.success('删除成功')
  deleteVisible.value = false
  loadList()
}

const statusText = (value: number) => {
  const item = statusOptions.find((it) => it.value === value)
  return item ? item.label : '-'
}

const statusTheme = (value: number) => {
  const map = { 0: 'warning', 1: 'primary', 2: 'success', 3: 'default' } as Record<number, string>
  return map[value] || 'default'
}

onMounted(() => {
  loadList()
  loadOptions()
})
</script>

<style scoped lang="less">
.search-box {
  padding: 16px 16px 0;
}

.wt-120 {
  width: 120px;
}

.wt-160 {
  width: 160px;
}

.wt-280 {
  width: 280px;
}

.status-footer {
  margin-top: 24px;
  text-align: right;
}
</style>
