<!-- 对话式 BI（FR-3.26.01 / 14.5 FR-3.26）：预定义指标域只读聚合 + LLM 生成；无 key 时降级本地模板并标注来源 -->
<template>
  <div class="ops-scope min-h bg-wt bi-page">
    <!-- 页头 -->
    <div class="ops-page-head">
      <div>
        <div class="ops-page-title">对话式 BI</div>
        <div class="ops-page-desc">
          自然语言查询运营数据：仅开放预定义指标域（床位/老人/入住/事故/任务/评估），不支持任意 SQL
        </div>
      </div>
      <t-space>
        <t-button variant="outline" @click="loadMetrics">支持范围</t-button>
        <t-button theme="primary" @click="handleNewSession">新建会话</t-button>
      </t-space>
    </div>

    <div class="bi-body">
      <!-- 会话侧栏 -->
      <div class="session-panel">
        <div class="session-list">
          <div
            v-for="item in sessions"
            :key="item.id"
            class="session-item"
            :class="{ active: item.id === currentSessionId }"
            @click="handleSelectSession(item)"
          >
            <div class="session-row">
              <div class="session-title">{{ item.title || '新的对话' }}</div>
              <t-space v-if="item.id === currentSessionId" :size="4" @click.stop>
                <t-link theme="default" size="small" @click="handleFinishSession">结束</t-link>
                <t-link theme="danger" size="small" @click="handleRemoveSession(item.id)">删除</t-link>
              </t-space>
            </div>
            <div class="session-meta">
              <span>{{ SESSION_STATUS_LABEL[item.status] ?? item.status }}</span>
              <span class="session-time">{{ (item.createTime || '').slice(5, 16) }}</span>
            </div>
          </div>
          <div v-if="!sessions.length" class="session-empty">暂无会话，点击右上角「新建会话」</div>
        </div>
      </div>

      <!-- 对话区 -->
      <div class="chat-panel">
        <div ref="messageListRef" class="message-list">
          <div v-if="!messages.length" class="chat-welcome">
            <div class="welcome-title">试试这样问</div>
            <div class="welcome-chips">
              <t-tag
                v-for="m in metricExamples"
                :key="m.code"
                theme="primary"
                variant="light"
                class="chip"
                @click="handleAskExample(m.example)"
              >
                {{ m.name }}：{{ m.example }}
              </t-tag>
            </div>
            <div class="welcome-note">
              回答由系统按当前账号数据范围聚合生成；未配置大模型时使用本地模板结果（回答中已标注来源）。
            </div>
          </div>

          <div v-for="(msg, index) in messages" :key="index" class="message-row" :class="msg.role">
            <div class="bubble">
              <template v-if="msg.role === 'user'">
                <div class="text">{{ msg.text }}</div>
              </template>
              <template v-else>
                <div v-if="msg.metricName || msg.model" class="answer-meta">
                  <t-tag size="small" variant="light" theme="default" v-if="msg.metricName">
                    {{ msg.metricName }}
                  </t-tag>
                  <span class="meta-text">{{ msg.model || 'mock-template' }}</span>
                  <span class="meta-text" v-if="msg.elapsedMs != null">{{ msg.elapsedMs }}ms</span>
                </div>
                <div class="markdown-body" v-html="renderMarkdown(msg.text)"></div>
                <div v-if="streaming && index === messages.length - 1" class="streaming">
                  <span class="dot"></span><span class="dot"></span><span class="dot"></span>
                </div>
              </template>
            </div>
          </div>
        </div>

        <!-- 输入区 -->
        <div class="input-bar">
          <t-textarea
            v-model="question"
            :autosize="{ minRows: 1, maxRows: 4 }"
            placeholder="输入问题，例如：现在床位占用情况怎么样？"
            :disabled="streaming"
            @enter="handleSend"
          />
          <t-button theme="primary" :loading="streaming" :disabled="!question.trim()" @click="handleSend">
            发送
          </t-button>
        </div>
      </div>
    </div>

    <!-- 支持范围弹窗 -->
    <t-dialog v-model:visible="metricVisible" header="支持的指标域" width="720px" :footer="false">
      <t-table :data="metrics" :columns="METRIC_COLUMNS" row-key="code" size="small" :pagination="false">
        <template #keywords="{ row }">
          <span class="metric-keywords">{{ row.keywords }}</span>
        </template>
      </t-table>
      <div class="metric-note">
        指标域白名单可在「运营配置中心-规则配置」(bi.metric.whitelist) 调整；统计口径以业务确认为准。
      </div>
    </t-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import { MessagePlugin } from 'tdesign-vue-next'
import {
  finishBiSession,
  getBiAnswerList,
  getBiMetrics,
  getBiSessionPage,
  removeBiSession,
  saveBiSession,
  streamBi
} from '@/api/bi'
import type { BiMetric, BiSession } from '@/api/bi'

const METRIC_COLUMNS = [
  { colKey: 'name', title: '指标域', width: 120 },
  { colKey: 'code', title: '编码', width: 150 },
  { colKey: 'keywords', title: '识别关键词', minWidth: 200 },
  { colKey: 'example', title: '示例问法', minWidth: 200 }
]

const SESSION_STATUS_LABEL: Record<string, string> = { '0': '进行中', '1': '已结束' }

interface ChatMessage {
  role: 'user' | 'assistant'
  text: string
  metricCode?: string
  metricName?: string
  model?: string
  elapsedMs?: number
}

const sessions = ref<Array<BiSession & { title?: string; createTime?: string }>>([])
const currentSessionId = ref<number | null>(null)
const messages = ref<ChatMessage[]>([])
const question = ref('')
const streaming = ref(false)
const metricVisible = ref(false)
const metrics = ref<BiMetric[]>([])
const messageListRef = ref<HTMLElement | null>(null)

const metricExamples = computed(() =>
  metrics.value.map((m) => ({ code: m.code, name: m.name, example: m.example }))
)

onMounted(async () => {
  await Promise.all([loadSessions(), loadMetrics()])
})

async function loadSessions() {
  const res: any = await getBiSessionPage({ pageNum: 1, pageSize: 50 })
  sessions.value = res?.data?.records || []
  if (!currentSessionId.value && sessions.value.length) {
    handleSelectSession(sessions.value[0])
  }
}

async function loadMetrics() {
  const res: any = await getBiMetrics()
  metrics.value = res?.data || []
}

function metricNameOf(code?: string) {
  return metrics.value.find((m) => m.code === code)?.name
}

async function handleSelectSession(item: BiSession) {
  if (currentSessionId.value === item.id) return
  currentSessionId.value = item.id
  const res: any = await getBiAnswerList(item.id)
  const answers = res?.data || []
  const list: ChatMessage[] = []
  for (const a of answers) {
    list.push({ role: 'user', text: a.question })
    list.push({
      role: 'assistant',
      text: a.answer,
      metricCode: a.metricCode,
      metricName: metricNameOf(a.metricCode),
      model: a.model,
      elapsedMs: a.elapsedMs
    })
  }
  messages.value = list
  scrollToBottom()
}

async function handleNewSession() {
  const res: any = await saveBiSession({ title: '新的对话', status: '0' })
  const id = res?.data
  sessions.value.unshift({ id, title: '新的对话', status: '0' } as BiSession)
  currentSessionId.value = id
  messages.value = []
}

async function handleAskExample(example: string) {
  question.value = example
  handleSend()
}

async function handleSend() {
  const text = question.value.trim()
  if (!text || streaming.value) return
  question.value = ''
  messages.value.push({ role: 'user', text })
  messages.value.push({ role: 'assistant', text: '' })
  streaming.value = true
  scrollToBottom()

  try {
    let acc = ''
    await streamBi(
      { sessionId: currentSessionId.value ?? undefined, question: text, stream: 1 },
      (chunk) => {
        acc += chunk
        messages.value[messages.value.length - 1].text = acc
        scrollToBottom()
      }
    )
    // 流式完成后回填来源信息（会话内最近一条回答）
    const res: any = await getBiAnswerList(currentSessionId.value ?? 0)
    const latest = (res?.data || []).slice(-1)[0]
    if (latest) {
      const last = messages.value[messages.value.length - 1]
      last.metricCode = latest.metricCode
      last.metricName = metricNameOf(latest.metricCode)
      last.model = latest.model
      last.elapsedMs = latest.elapsedMs
    }
  } catch (e: any) {
    messages.value[messages.value.length - 1].text =
      '抱歉，回答生成失败，请稍后重试。' + (e?.message ? `（${e.message}）` : '')
    MessagePlugin.error('流式回答失败')
  } finally {
    streaming.value = false
    await loadSessions()
  }
}

function renderMarkdown(text: string) {
  if (!text) return '<span style="color:#999">正在生成…</span>'
  const html = marked.parse(text, { async: false }) as string
  return DOMPurify.sanitize(html)
}

function scrollToBottom() {
  nextTick(() => {
    const el = messageListRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

async function handleFinishSession() {
  if (!currentSessionId.value) return
  await finishBiSession(currentSessionId.value)
  MessagePlugin.success('会话已结束')
  await loadSessions()
}

async function handleRemoveSession(id: number) {
  await removeBiSession([id])
  MessagePlugin.success('会话已删除')
  if (currentSessionId.value === id) {
    currentSessionId.value = null
    messages.value = []
  }
  await loadSessions()
}
</script>

<style lang="less" scoped>
.bi-body {
  display: flex;
  gap: 12px;
  height: calc(100vh - 220px);
  min-height: 480px;
}

.session-panel {
  width: 260px;
  flex-shrink: 0;
  border: 1px solid var(--td-border-level-1-color, #e7e7e7);
  border-radius: var(--radius-md);
  background: var(--td-bg-color-container, #fff);
  overflow-y: auto;
}

.session-item {
  padding: 10px 12px;
  border-bottom: 1px solid var(--td-border-level-1-color, #f0f0f0);
  cursor: pointer;

  &:hover {
    background: var(--td-bg-color-container-hover, #f5f5f5);
  }

  &.active {
    background: var(--td-brand-color-light, #e6f4ff);
  }
}

.session-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.session-title {
  font-size: 13px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-meta {
  display: flex;
  justify-content: space-between;
  margin-top: 4px;
  font-size: 12px;
  color: var(--td-text-color-placeholder, #888);
}

.session-empty {
  padding: 24px 12px;
  font-size: 12px;
  color: var(--td-text-color-placeholder, #888);
  text-align: center;
}

.chat-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--td-border-level-1-color, #e7e7e7);
  border-radius: var(--radius-md);
  background: var(--td-bg-color-container, #fff);
  overflow: hidden;
}

.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
}

.chat-welcome {
  .welcome-title {
    font-size: 15px;
    font-weight: 600;
    margin-bottom: 12px;
  }

  .welcome-chips {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }

  .chip {
    cursor: pointer;
  }

  .welcome-note {
    margin-top: 16px;
    font-size: 12px;
    color: var(--td-text-color-placeholder, #888);
  }
}

.message-row {
  display: flex;
  margin-bottom: 14px;

  &.user {
    justify-content: flex-end;

    .bubble {
      background: var(--td-brand-color-light, #e6f4ff);
      border-radius: var(--radius-md) var(--radius-md) 0 var(--radius-md);
      max-width: 70%;
      padding: 8px 12px;
    }
  }

  &.assistant {
    justify-content: flex-start;

    .bubble {
      background: var(--td-bg-color-secondarypage, #fafafa);
      border-radius: var(--radius-md) var(--radius-md) var(--radius-md) 0;
      max-width: 86%;
      padding: 8px 12px;
    }
  }

  .text {
    font-size: 13px;
    white-space: pre-wrap;
  }
}

.answer-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;

  .meta-text {
    font-size: 12px;
    color: var(--td-text-color-placeholder, #888);
  }
}

.markdown-body {
  font-size: 13px;
  line-height: 1.7;

  :deep(table) {
    border-collapse: collapse;
    margin: 8px 0;

    th,
    td {
      border: 1px solid var(--td-border-level-1-color, #e7e7e7);
      padding: 4px 10px;
      text-align: left;
    }
  }

  :deep(p) {
    margin: 4px 0;
  }

  :deep(blockquote) {
    margin: 8px 0;
    padding-left: 10px;
    border-left: 3px solid var(--td-brand-color, #0052d9);
    color: var(--td-text-color-secondary, #555);
  }

  :deep(pre) {
    background: var(--td-bg-color-secondarypage, #f5f5f5);
    padding: 8px;
    border-radius: var(--radius-sm);
    overflow-x: auto;
  }
}

.streaming {
  margin-top: 6px;

  .dot {
    display: inline-block;
    width: 5px;
    height: 5px;
    margin-right: 4px;
    border-radius: 50%;
    background: var(--td-brand-color, #0052d9);
    animation: blink 1s infinite ease-in-out;

    &:nth-child(2) {
      animation-delay: 0.2s;
    }

    &:nth-child(3) {
      animation-delay: 0.4s;
    }
  }
}

@keyframes blink {
  0%,
  100% {
    opacity: 0.25;
  }
  50% {
    opacity: 1;
  }
}

.input-bar {
  display: flex;
  gap: 8px;
  align-items: flex-end;
  padding: 10px 12px;
  border-top: 1px solid var(--td-border-level-1-color, #e7e7e7);
}

.metric-keywords {
  font-size: 12px;
  color: var(--td-text-color-secondary, #555);
}

.metric-note {
  margin-top: 12px;
  font-size: 12px;
  color: var(--td-text-color-placeholder, #888);
}
</style>
