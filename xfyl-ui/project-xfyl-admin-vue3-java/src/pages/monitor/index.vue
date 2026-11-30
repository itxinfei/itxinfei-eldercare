<!-- 系统监控面板 -->
<template>
  <div class="min-h serveGrade bg-wt">
    <t-row :gutter="16">
      <!-- 服务器监控 -->
      <t-col :xs="12" :xl="8">
        <t-card title="服务器监控" class="monitor-card">
          <template #actions>
            <t-button theme="primary" variant="text" @click="loadServer">刷新</t-button>
          </template>
          <div v-if="serverData" class="monitor-grid">
            <!-- CPU -->
            <div class="monitor-item">
              <div class="item-label">CPU 使用率</div>
              <div class="item-value">{{ serverData.cpu.usage }}%</div>
              <t-progress :percentage="Number(serverData.cpu.usage)" theme="line" />
              <div class="item-desc">核心数：{{ serverData.cpu.logicalCoreCount }}（物理 {{ serverData.cpu.physicalCoreCount }}）</div>
            </div>
            <!-- 内存 -->
            <div class="monitor-item">
              <div class="item-label">内存使用率</div>
              <div class="item-value">{{ serverData.memory.usage }}%</div>
              <t-progress :percentage="Number(serverData.memory.usage)" theme="line" />
              <div class="item-desc">已用 {{ formatBytes(serverData.memory.used) }} / 共 {{ formatBytes(serverData.memory.total) }}</div>
            </div>
            <!-- 磁盘 -->
            <div class="monitor-item">
              <div class="item-label">磁盘使用率</div>
              <div class="item-value">{{ serverData.disk.usage }}%</div>
              <t-progress :percentage="Number(serverData.disk.usage)" theme="line" />
              <div class="item-desc">已用 {{ formatBytes(serverData.disk.used) }} / 共 {{ formatBytes(serverData.disk.total) }}</div>
            </div>
            <!-- JVM 堆内存 -->
            <div class="monitor-item">
              <div class="item-label">JVM 堆内存使用率</div>
              <div class="item-value">{{ serverData.jvm.heapUsage }}%</div>
              <t-progress :percentage="Number(serverData.jvm.heapUsage)" theme="line" />
              <div class="item-desc">已用 {{ formatBytes(serverData.jvm.heapUsed) }} / 最大 {{ formatBytes(serverData.jvm.heapMax) }}</div>
            </div>
            <!-- 其他指标 -->
            <div class="monitor-item">
              <div class="item-label">JVM 信息</div>
              <div class="item-desc">{{ serverData.jvm.name }} {{ serverData.jvm.version }}</div>
              <div class="item-desc">线程数：{{ serverData.jvm.threadCount }}，运行时长：{{ formatUptime(serverData.jvm.uptime) }}</div>
            </div>
            <div class="monitor-item">
              <div class="item-label">CPU 型号</div>
              <div class="item-desc textOverflow" :title="serverData.cpu.name">{{ serverData.cpu.name }}</div>
            </div>
          </div>
          <t-empty v-else description="暂无服务器数据" />
        </t-card>
      </t-col>

      <!-- 右侧：Redis + 在线用户 -->
      <t-col :xs="12" :xl="4">
        <t-card title="Redis 监控" class="monitor-card">
          <template #actions>
            <t-button theme="primary" variant="text" @click="loadRedis">刷新</t-button>
          </template>
          <div v-if="redisData" class="redis-list">
            <div class="redis-row"><span>版本</span><b>{{ redisData.info.redis_version }}</b></div>
            <div class="redis-row"><span>运行模式</span><b>{{ redisData.info.redis_mode }}</b></div>
            <div class="redis-row"><span>已用内存</span><b>{{ redisData.info.used_memory_human }}</b></div>
            <div class="redis-row"><span>连接数</span><b>{{ redisData.info.connected_clients }}</b></div>
            <div class="redis-row"><span>键数量</span><b>{{ redisData.dbSize }}</b></div>
            <div class="redis-row"><span>命中率</span><b>{{ redisData.info.keyspace_hits }}</b></div>
          </div>
          <t-empty v-else description="暂无 Redis 数据" />
        </t-card>

        <t-card title="在线用户" class="monitor-card">
          <template #actions>
            <t-button theme="primary" variant="text" @click="loadOnline">刷新</t-button>
          </template>
          <div v-if="onlineData" class="online-box">
            <div class="online-count">{{ onlineData.onlineCount }}</div>
            <div class="online-tip">当前在线用户数</div>
            <t-tag v-for="(item, index) in onlineData.onlineUsers" :key="index" theme="primary" variant="light" class="online-tag">
              {{ item }}
            </t-tag>
          </div>
          <t-empty v-else description="暂无在线用户数据" />
        </t-card>
      </t-col>
    </t-row>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { getRedisMonitor, getServerMonitor, getOnlineUsers } from '@/api/monitor'

const serverData = ref<any>(null)
const redisData = ref<any>(null)
const onlineData = ref<any>(null)

// 加载服务器监控
const loadServer = async () => {
  const res = await getServerMonitor()
  serverData.value = res.data
}
// 加载 Redis 监控
const loadRedis = async () => {
  const res = await getRedisMonitor()
  redisData.value = res.data
}
// 加载在线用户
const loadOnline = async () => {
  const res = await getOnlineUsers()
  onlineData.value = res.data
}

// 字节格式化
const formatBytes = (bytes: number) => {
  if (!bytes || bytes <= 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB', 'TB']
  const idx = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1)
  return (bytes / Math.pow(1024, idx)).toFixed(2) + ' ' + units[idx]
}

// 运行时长格式化
const formatUptime = (ms: number) => {
  if (!ms) return '0 秒'
  const seconds = Math.floor(ms / 1000)
  if (seconds < 60) return seconds + ' 秒'
  if (seconds < 3600) return Math.floor(seconds / 60) + ' 分钟'
  if (seconds < 86400) return Math.floor(seconds / 3600) + ' 小时 ' + Math.floor((seconds % 3600) / 60) + ' 分钟'
  return Math.floor(seconds / 86400) + ' 天 ' + Math.floor((seconds % 86400) / 3600) + ' 小时'
}

onMounted(() => {
  loadServer()
  loadRedis()
  loadOnline()
})
</script>

<style scoped>
.monitor-card {
  margin-bottom: 16px;
}
.monitor-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}
.monitor-item {
  padding: 12px;
  border: 1px solid var(--td-component-stroke);
  border-radius: var(--radius-md);
}
.item-label {
  color: var(--td-text-color-secondary);
  margin-bottom: 8px;
}
.item-value {
  font-size: 24px;
  font-weight: 600;
  color: var(--td-brand-color);
  margin-bottom: 8px;
}
.item-desc {
  margin-top: 8px;
  color: var(--td-text-color-secondary);
  font-size: 12px;
}
.redis-list .redis-row {
  display: flex;
  justify-content: space-between;
  padding: 8px 0;
  border-bottom: 1px solid var(--td-component-stroke);
  font-size: 13px;
}
.redis-list .redis-row:last-child {
  border-bottom: none;
}
.online-box {
  text-align: center;
}
.online-count {
  font-size: 40px;
  font-weight: 700;
  color: var(--td-brand-color);
}
.online-tip {
  color: var(--td-text-color-secondary);
  margin-bottom: 12px;
}
.online-tag {
  margin: 4px;
}
</style>
