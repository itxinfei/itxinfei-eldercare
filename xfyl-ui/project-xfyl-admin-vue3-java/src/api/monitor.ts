import { request } from '@/utils/request'

// Redis 监控
export function getRedisMonitor() {
  return request.get({
    url: '/monitor/redis'
  })
}

// 服务器监控（CPU/内存/磁盘/JVM）
export function getServerMonitor() {
  return request.get({
    url: '/monitor/server'
  })
}

// 在线用户监控
export function getOnlineUsers() {
  return request.get({
    url: '/monitor/online-users'
  })
}
