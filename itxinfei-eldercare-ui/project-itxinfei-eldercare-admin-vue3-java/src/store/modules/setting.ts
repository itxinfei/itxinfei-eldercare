import { defineStore } from 'pinia'
import keys from 'lodash/keys'
import { LIGHT_CHART_COLORS, DARK_CHART_COLORS } from '@/utils/color'
import STYLE_CONFIG from '@/config/style'
import { store } from '@/store'

const state = {
  ...STYLE_CONFIG,
  showSettingPanel: false,
  colorList: [] as any[], // 颜色列表
  chartColors: [] as any[],
  requestList: [] as any[] // 当前页面下所有的请求接口列表
}
// TState是state的类型
export type TState = typeof state
// 设置主题风格
// 修改点：显式 state 类型泛型，规避 pinia 4.1.0 + persistedstate 4.7.1 下对象形式 persist 的重载推断失败
export const useSettingStore = defineStore('setting', {
  state: () => state,
  getters: {
    showSidebarLogo: (state) => state.layout === 'side', // 侧边栏logo
    showHeaderLogo: (state) => state.layout !== 'side', // 顶部栏logo
    displayMode: (state) => {
      if (state.mode === 'auto') {
        // 修复点：原 prefers-color-scheme:black 语法错误，应为 prefers-color-scheme:dark
        const media = window.matchMedia('(prefers-color-scheme: dark)')
        if (media.matches) {
          return 'dark'
        }
        return 'light'
      }
      return state.mode
    }
  },
  actions: {
    changeMode(mode: 'dark' | 'light') {
      let theme = mode
      // 修复点：原 prefers-color-scheme:black 语法错误，应为 prefers-color-scheme:dark
      const media = window.matchMedia('(prefers-color-scheme: dark)')
      if (media.matches) {
        theme = 'dark'
      } else {
        theme = 'light'
      }
      const isDarkMode = theme === 'dark'

      document.documentElement.setAttribute(
        'theme-mode',
        isDarkMode ? 'dark' : ''
      )
      // 图表颜色
      this.chartColors = isDarkMode ? DARK_CHART_COLORS : LIGHT_CHART_COLORS
    },
    // 改变主题颜色
    changeBrandTheme(brandTheme: string) {
      document.documentElement.setAttribute('theme-color', brandTheme)
    },
    // 添加颜色
    addColor(payload: any) {
      this.colorList = { ...this.colorList, ...payload }
    },
    // 更新配置
    updateConfig(payload: Partial<TState>) {
      // 判断点击的是哪一种配置
      for (const key in payload) {
        if (payload[key] !== undefined) {
          // 将点击的配置赋值给this[key]
          this[key] = payload[key]
        }
        if (key === 'mode') {
          this.changeMode(payload[key])
        }
        if (key === 'brandTheme') {
          this.changeBrandTheme(payload[key])
        }
      }
    },
    // 将当前页面所有请求添加到请求队列
    addRequestList(request) {
      this.requestList.push(request)
    },
    addRequestListRes(index, res) {
      this.requestList[index].res = res
    },
    clearRequestList() {
      this.requestList = []
    }
  },
  persist: {
    // 修改点：插件 v4 将 paths 改为 pick（v3→v4 breaking change），语义不变
    pick: [...keys(STYLE_CONFIG), 'colorList', 'chartColors']
  }
})

export function getSettingStore() {
  return useSettingStore(store)
}
