<template>
  <t-row :gutter="24" class="row-container">
    <t-col :xs="12" :xl="9">
      <t-card title="" class="dashboard-chart-card">
        <div class="condition">
          <t-tabs :value="tabActive" @change="changeTab">
            <t-tab-panel :value="0" label="收益情况">
              <div
                id="monitorContainer"
                ref="monitorContainer"
                class="monitorContainer"
              />
            </t-tab-panel>
            <t-tab-panel :value="1" label="入退情况">
              <div
                id="enterContainer"
                ref="enterContainer"
                class="monitorContainer"
              />
            </t-tab-panel>
            <t-tab-panel :value="2" label="服务情况">
              <div
                id="serveContainer"
                ref="serveContainer"
                class="monitorContainer"
              />
            </t-tab-panel>
          </t-tabs>
          <div class="times">
            <ul class="date">
              <li
                v-for="(item, index) in dateData"
                :key="index"
                :class="active === index ? 'active' : ''"
                @click="changeActive(index)"
              >
                {{ item }}
              </li>
            </ul>
            <div class="dateCon">{{ startDate }} 至 {{ endDate }}</div>
          </div>
        </div>
      </t-card>
    </t-col>
    <t-col :xs="12" :xl="3">
      <t-card
        title="常用功能"
        :subtitle="currentMonth"
        class="dashboard-chart-card"
      >
        <ul class="useList">
          <router-link to="/active/backlogAfter">
            <t-badge :count="backlogData.length + '+'">
              <span class="backlogIcon"></span>
            </t-badge>

            <p>待办事项</p></router-link
          >
          <router-link to="/finance/enterAccount">
            <span class="financeIcon"></span>
            <p>财务列表</p>
          </router-link>
          <router-link to="/order/refund">
            <span class="refundIcon"></span>
            <p>退款管理</p>
          </router-link>
          <router-link to="/order/olist">
            <span class="orderIcon"></span>
            <p>订单管理</p>
          </router-link>
          <router-link to="/enterQuit/enterDetails">
            <span class="checkIcon"></span>
            <p>入住申请</p>
          </router-link>
          <router-link to="/enterQuit/quitDetails">
            <span class="backIcon"></span>
            <p>退住申请</p>
          </router-link>
          <router-link to="">
            <span class="leaveIcon"></span>
            <p>请假申请</p>
          </router-link>
          <router-link to="/appointment/subscribe">
            <span class="subscribeIcon"></span>
            <p>预约登记</p>
          </router-link>
        </ul>
      </t-card>
    </t-col>
  </t-row>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref, computed, nextTick } from 'vue'
import * as echarts from 'echarts/core'
import {
  TooltipComponent,
  LegendComponent,
  GridComponent
} from 'echarts/components'
import { PieChart, LineChart, BarChart } from 'echarts/charts'
import { CanvasRenderer } from 'echarts/renderers'
import {
  BACKLOG_DATA_A,
  BACKLOG_DATA_B,
  BACKLOG_DATA_C,
  TODAY_NUM_A,
  TODAY_NUM_B,
  TODAY_NUM_C,
  TODAY_TIME,
  WEEK_DATA,
  WEEK_NUM_A,
  WEEK_NUM_B,
  WEEK_NUM_C,
  MONTH_NUM_A,
  MONTH_NUM_B,
  MONTH_NUM_C,
  TODAY_EARNING_NUM_A,
  TODAY_EARNING_NUM_B,
  TODAY_EARNING_NUM_C,
  WEEK_EARNING_NUM_A,
  WEEK_EARNING_NUM_B,
  WEEK_EARNING_NUM_C,
  MONTH_EARNING_NUM_A,
  MONTH_EARNING_NUM_B,
  MONTH_EARNING_NUM_C,
  TODAY_SERVE_NUM_A,
  TODAY_SERVE_NUM_B,
  TODAY_SERVE_NUM_C,
  WEEK_SERVE_NUM_A,
  WEEK_SERVE_NUM_B,
  WEEK_SERVE_NUM_C,
  MONTH_SERVE_NUM_A,
  MONTH_SERVE_NUM_B,
  MONTH_SERVE_NUM_C
} from '../constants'
import { useSettingStore } from '@/store'
import { getDashboardStatistics } from '@/api/dashboard'

import {
  getLineChartDataSet,
  getIncomeChartDataSet,
  getServeChartDataSet
} from '../index'
import { getMonthInfo, getDateInfo } from '@/utils/date'

echarts.use([
  TooltipComponent,
  LegendComponent,
  PieChart,
  GridComponent,
  LineChart,
  BarChart,
  CanvasRenderer
])
const dateData = ref(['今日', '本周', '本月'])
// 修改点：模板 subtitle 引用了未定义的 currentMonth（TS2304），补定义为当前年月
const currentMonth = ref(`${new Date().getFullYear()}-${new Date().getMonth() + 1}`)
const active = ref(0)
const store = useSettingStore()
const tabActive = ref(0)
// 修改点：days 为当月天数（number），原 ref([]) 推断为 any[] 导致赋值/比较报 TS2322/TS2365，改为 number
const days = ref(0)
const chartColors = computed(() => store.chartColors)
const startDate = ref<any>()
const endDate = ref<any>()

let monitorContainer: HTMLElement // 收益情况
let enterContainer: HTMLElement // 入退情况
let serveContainer: HTMLElement // 服务情况
let monitorChart: echarts.ECharts
const todayNumData = ref(TODAY_NUM_A) // 收益今日
const weekNumData = ref(WEEK_NUM_A) // 收益周
// 修改点：MONTH_NUM_A/B/C 内部 incomeData/refundData 类型不一致（string[] vs number[]），桥接 any 兼容
const monNumData = ref<any>(MONTH_NUM_A) // 收益月
const todayEarningData = ref(TODAY_EARNING_NUM_A) // 入退今日
const weekEarningData = ref(WEEK_EARNING_NUM_A) // 入退周
const montyEarningData = ref(MONTH_EARNING_NUM_A) // 入退月
const todayServeData = ref(TODAY_SERVE_NUM_A) // 服务情况今日
const weekServeData = ref(WEEK_SERVE_NUM_A) // 服务情况周
const montyServeData = ref(MONTH_SERVE_NUM_A) // 服务情况月
const backlogData = ref(BACKLOG_DATA_A) // 待办事项
// 收益情况
const renderMonitorChart = () => {
  // 修改点：切换 tab 前先释放上一个图表实例，避免内存泄漏
  monitorChart?.dispose()
  monitorContainer = document.getElementById('monitorContainer') as HTMLElement
  monitorChart = echarts.init(monitorContainer)

  getDate()
  monitorChart.setOption(
    getLineChartDataSet(
      (chartColors as any).value,
      todayNumData.value,
      TODAY_TIME
    )
  )
}
// 入退情况
const enterMonitorChart = () => {
  // 修改点：切换 tab 前先释放上一个图表实例，避免内存泄漏
  monitorChart?.dispose()
  enterContainer = document.getElementById('enterContainer') as HTMLElement
  monitorChart = echarts.init(enterContainer)

  getDate()
  monitorChart.setOption(
    getIncomeChartDataSet(
      (chartColors as any).value,
      todayEarningData.value,
      TODAY_TIME
    )
  )
}
// 服务情况

const serveMonitorChart = () => {
  // 修改点：切换 tab 前先释放上一个图表实例，避免内存泄漏
  monitorChart?.dispose()
  // 修改点：修正容器引用，原代码误用了 enterContainer（入退情况容器）
  serveContainer = document.getElementById('serveContainer') as HTMLElement
  monitorChart = echarts.init(serveContainer)

  getDate()
  monitorChart.setOption(
    getServeChartDataSet(
      (chartColors as any).value,
      todayServeData.value,
      TODAY_TIME
    )
  )
}
const renderCharts = () => {
  if (tabActive.value === 0) {
    renderMonitorChart()
  } else if (tabActive.value === 1) {
    enterMonitorChart()
  } else {
    serveMonitorChart()
  }
}

onMounted(() => {
  nextTick(async () => {
    // 修改点：优先拉取真实看板统计（收益/入退/服务 今日/周/月），接口失败时回退原有 3 套演示数据轮换
    try {
      const res = await getDashboardStatistics()
      if (res.code === 200 && res.data) {
        const { income, earning, serve } = res.data
        if (income && income.today && income.week && income.month) {
          todayNumData.value = income.today
          weekNumData.value = income.week
          monNumData.value = income.month
        }
        if (earning && earning.today && earning.week && earning.month) {
          todayEarningData.value = earning.today
          weekEarningData.value = earning.week
          montyEarningData.value = earning.month
        }
        if (serve && serve.today && serve.week && serve.month) {
          todayServeData.value = serve.today
          weekServeData.value = serve.week
          montyServeData.value = serve.month
        }
        renderCharts()
        return
      }
    } catch (e) {
      // 接口异常回退演示数据
      console.warn('看板统计接口获取失败，使用演示数据', e)
    }
    // 3套数据3天出现一次
    const date = getMonthInfo(new Date())
    const num = (date.surplusDay + 1) % 3
    if (num === 1) {
      todayNumData.value = TODAY_NUM_A
      weekNumData.value = WEEK_NUM_A
      monNumData.value = MONTH_NUM_A
      todayEarningData.value = TODAY_EARNING_NUM_A // 入退今日
      weekEarningData.value = WEEK_EARNING_NUM_A
      montyEarningData.value = MONTH_EARNING_NUM_A
      todayServeData.value = TODAY_SERVE_NUM_A // 服务今日
      weekServeData.value = WEEK_SERVE_NUM_A
      montyServeData.value = MONTH_SERVE_NUM_A
      backlogData.value = BACKLOG_DATA_A
    } else if (num === 2) {
      todayNumData.value = TODAY_NUM_B
      weekNumData.value = WEEK_NUM_B
      monNumData.value = MONTH_NUM_B
      todayEarningData.value = TODAY_EARNING_NUM_B
      weekEarningData.value = WEEK_EARNING_NUM_B
      montyEarningData.value = MONTH_EARNING_NUM_B
      todayServeData.value = TODAY_SERVE_NUM_B
      weekServeData.value = WEEK_SERVE_NUM_B
      montyServeData.value = MONTH_SERVE_NUM_B
      backlogData.value = BACKLOG_DATA_B
    } else {
      todayNumData.value = TODAY_NUM_C
      weekNumData.value = WEEK_NUM_C
      monNumData.value = MONTH_NUM_C
      todayEarningData.value = TODAY_EARNING_NUM_C
      weekEarningData.value = WEEK_EARNING_NUM_C
      montyEarningData.value = MONTH_EARNING_NUM_C
      todayServeData.value = TODAY_SERVE_NUM_C
      weekServeData.value = WEEK_SERVE_NUM_C
      montyServeData.value = MONTH_SERVE_NUM_C
      backlogData.value = BACKLOG_DATA_C
    }

    renderCharts()
  })
})
// 修改点：组件卸载时释放图表实例，防止内存泄漏
onUnmounted(() => {
  monitorChart?.dispose()
})
// 触发 tab
const changeTab = (e) => {
  tabActive.value = e
  active.value = 0
  nextTick(() => {
    renderCharts()
    getDataInfo()
  })
}
const getDataInfo = () => {
  const dayArr: any[] = [] // 天数
  let timeArr: any = [] // 日、周、月份
  let dateArr: any = [] // 数据
  let todayData: any = null // 今天数据
  let weekData: any = null // 周数据
  let montyData: any = null // 月数据
  if (tabActive.value === 0) {
    todayData = todayNumData.value
    weekData = weekNumData.value
    montyData = monNumData.value
  } else if (tabActive.value === 1) {
    todayData = todayEarningData.value
    weekData = weekEarningData.value
    montyData = montyEarningData.value
  } else {
    todayData = todayServeData.value
    weekData = weekServeData.value
    montyData = montyServeData.value
  }
  if (active.value === 0) {
    getDate()
    timeArr = TODAY_TIME
    dateArr = todayData
  } else if (active.value === 1) {
    startDate.value = getStartDayOfWeek(new Date())
    endDate.value = getEndDayOfWeek(new Date())
    timeArr = WEEK_DATA
    dateArr = weekData
  } else {
    const date = getMonty()
    startDate.value = getDateInfo(date.firstDay)
    endDate.value = getDateInfo(date.lastDay)
    const month = getMonthInfo(new Date())
    days.value = month.days

    for (let i = 0; i < days.value; i++) {
      dayArr.push(i + 1)
    }
    timeArr = dayArr
    dateArr = montyData
  }
  if (tabActive.value === 0) {
    monitorChart.setOption(
      getLineChartDataSet((chartColors as any).value, dateArr, timeArr)
    )
  } else if (tabActive.value === 1) {
    monitorChart.setOption(
      getIncomeChartDataSet((chartColors as any).value, dateArr, timeArr)
    )
  } else {
    monitorChart.setOption(
      getServeChartDataSet((chartColors as any).value, dateArr, timeArr)
    )
  }
}
// 触发本日、本周、本月
const changeActive = (i) => {
  active.value = i
  getDataInfo()
}
// 获取本日
const getDate = () => {
  startDate.value = getDateInfo(new Date())
  endDate.value = getDateInfo(new Date())
}
// 获得本周的开始时间：
const getStartDayOfWeek = (time) => {
  const now = new Date(time) // 当前日期
  const nowDayOfWeek = now.getDay() // 今天本周的第几天
  const day = nowDayOfWeek || 7
  const nowDay = now.getDate() // 当前日
  const nowMonth = now.getMonth() // 当前月
  return formatDate(new Date(now.getFullYear(), nowMonth, nowDay + 0 - day)) // 0代表从周日至周六；1代表周一至周日
}
// 获得本周的结束时间：
const getEndDayOfWeek = (time) => {
  const now = new Date(time) // 当前日期
  const nowDayOfWeek = now.getDay() // 今天本周的第几天
  const day = nowDayOfWeek || 7
  const nowDay = now.getDate() // 当前日
  const nowMonth = now.getMonth() // 当前月
  return formatDate(new Date(now.getFullYear(), nowMonth, nowDay + 6 - day)) // 6代表从周日至周六；7代表周一至周日
}
// 日期格式化
const formatDate = (date) => {
  const myyear = date.getFullYear()
  let mymonth = date.getMonth() + 1
  let myweekday = date.getDate()
  if (mymonth < 10) {
    mymonth = `0${mymonth}`
  }
  if (myweekday < 10) {
    myweekday = `0${myweekday}`
  }
  return `${myyear}-${mymonth}-${myweekday}`
}
// 本月的开始结束时间
const getMonty = () => {
  const today = new Date()
  // 获取当前月份的第一天
  const firstDay = new Date(today.getFullYear(), today.getMonth(), 1)
  // 获取当前月份的最后一天
  const lastDay = new Date(today.getFullYear(), today.getMonth() + 1, 0)
  const date = {
    firstDay,
    lastDay
  }
  return date
}
</script>
