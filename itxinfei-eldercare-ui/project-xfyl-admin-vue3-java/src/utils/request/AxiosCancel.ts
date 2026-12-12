import type { AxiosRequestConfig, CancelToken, Canceler } from 'axios'
import axios from 'axios'
import isFunction from 'lodash/isFunction'
import isPlainObject from 'lodash/isPlainObject'

// 登记项：同时保存取消函数与其所属令牌，便于按"令牌归属"精确移除
interface PendingEntry {
  cancel: Canceler
  token: CancelToken
}

// 存储请求与取消令牌的键值对列表
let pendingMap = new Map<string, PendingEntry>()

// 序列化请求体：让"请求体不同的同 URL 请求"不被互相当作重复请求。
// 刻意不做键排序——请求在途时 axios 内部也会以 JSON.stringify 序列化同一个对象，
// 这里输出需与其保持一致，响应阶段才能用同一 key 精确移除。
const serializeData = (data: unknown): string => {
  if (data == null || data === '') {
    return ''
  }
  if (typeof data === 'string') {
    return data
  }
  if (isPlainObject(data) || Array.isArray(data)) {
    try {
      return JSON.stringify(data)
    } catch {
      // 循环引用等无法序列化的情况，不纳入 key
      return ''
    }
  }
  // FormData/Blob/File 等不可靠序列化，不纳入 key
  return ''
}

export const getPendingUrl = (config: AxiosRequestConfig) => {
  const key = [config.method, config.url].join('&')
  const body = serializeData(config.data)
  return body ? `${key}&${body}` : key
}

export class AxiosCanceler {
  // 添加请求到列表
  addPending(config: AxiosRequestConfig) {
    const url = getPendingUrl(config)
    // 已存在相同的在途请求：取消旧的并腾位（防重复提交）
    if (pendingMap.has(url)) {
      pendingMap.get(url)?.cancel()
      pendingMap.delete(url)
    }
    // 修复点：原写法 config.cancelToken || new axios.CancelToken(...)，
    // 若 config 已自带 cancelToken，工厂回调不会执行，请求永远不会被登记，后续无法取消/移除。
    // 这里始终新建令牌；注意须在构造函数外用变量接住 token——回调执行时赋值尚未完成。
    let cancel: Canceler | undefined
    const token = new axios.CancelToken((c) => {
      cancel = c
    })
    config.cancelToken = token
    pendingMap.set(url, { cancel: cancel as Canceler, token })
  }

  // 清空所有请求
  removeAllPending() {
    pendingMap.forEach((entry) => {
      if (entry.cancel && isFunction(entry.cancel)) entry.cancel()
    })
    pendingMap.clear()
  }

  // 响应结束后移除：仅当登记的令牌属于当前请求自身时才清理。
  // 同一 key 若已被更新的请求接管（当前 config 是被取消的旧请求），不能误删新请求的登记。
  removePending(config: AxiosRequestConfig) {
    const url = getPendingUrl(config)
    const entry = pendingMap.get(url)
    if (!entry) {
      return
    }
    if (config.cancelToken === entry.token) {
      pendingMap.delete(url)
    }
  }

  reset() {
    pendingMap = new Map<string, PendingEntry>()
  }
}
