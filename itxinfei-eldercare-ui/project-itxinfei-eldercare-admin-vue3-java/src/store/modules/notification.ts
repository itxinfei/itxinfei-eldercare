import { defineStore } from 'pinia'
import type { NotificationItem } from '@/types/interface'

// 修改点：原为 6 条硬编码演示通知（2021 年假数据）并 persist 入库，新系统无真实通知时会展示陈旧假消息。
// 清空为默认空列表，由真实业务/接口填充。
const msgData: NotificationItem[] = []

type MsgDataType = typeof msgData

export const useNotificationStore = defineStore('notification', {
  state: () => ({
    msgData
  }),
  getters: {
    unreadMsg: (state) =>
      state.msgData.filter((item: NotificationItem) => item.status),
    readMsg: (state) =>
      state.msgData.filter((item: NotificationItem) => !item.status)
  },
  actions: {
    setMsgData(data: MsgDataType) {
      this.msgData = data
    }
  },
  persist: true
})
