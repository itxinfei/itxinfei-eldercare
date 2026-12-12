<!-- AI 智能助手对话页 -->
<template>
  <div class="min-h serveGrade bg-wt ai-assistant">
    <t-card :bordered="false" class="chat-card">
      <template #title>
        <div class="chat-title">
          <span class="title-icon">🤖</span>
          <span>AI 智能助手</span>
        </div>
      </template>
      <template #subtitle>
        <span class="chat-subtitle">
          当前模式：{{ sourceText }}，可咨询入住流程、费用说明、护理项目、退住办理等
        </span>
      </template>
      <!-- 对话区域 -->
      <div ref="chatBodyRef" class="chat-body">
        <div v-if="messages.length === 0" class="chat-empty">
          <div class="empty-icon">💬</div>
          <div class="empty-text">您好，我是心飞养老院智能助手，请问有什么可以帮您？</div>
          <div class="empty-tips">
            <span v-for="tip in quickTips" :key="tip" class="tip-item" @click="quickAsk(tip)">
              {{ tip }}
            </span>
          </div>
        </div>
        <div
          v-for="(item, index) in messages"
          :key="index"
          class="chat-msg"
          :class="item.role === 'user' ? 'msg-user' : 'msg-assistant'"
        >
          <div class="msg-avatar">{{ item.role === 'user' ? '我' : '🤖' }}</div>
          <div class="msg-content">
            <div class="msg-bubble">{{ item.content }}</div>
            <div v-if="item.role === 'assistant' && item.source" class="msg-source">
              来源：{{ item.source === 'dashscope' ? '大模型' : '机构知识库' }}
            </div>
          </div>
        </div>
        <div v-if="loading" class="chat-msg msg-assistant">
          <div class="msg-avatar">🤖</div>
          <div class="msg-content">
            <div class="msg-bubble">正在思考中...</div>
          </div>
        </div>
      </div>
      <!-- 输入区域 -->
      <div class="chat-input">
        <t-textarea
          v-model="question"
          :autosize="{ minRows: 2, maxRows: 4 }"
          placeholder="请输入您的问题，例如：入住需要什么材料？"
          :maxlength="500"
          show-limit-number
          @keydown.enter.exact.prevent="handleSend"
        ></t-textarea>
        <t-button theme="primary" :loading="loading" class="send-btn" @click="handleSend">
          发送
        </t-button>
      </div>
    </t-card>
  </div>
</template>

<script setup lang="ts">
import { ref, nextTick } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { aiChat } from '@/api/ai'

// ------定义变量------
const messages = ref<Array<{ role: string; content: string; source?: string }>>([])
const question = ref('')
const loading = ref(false)
const sourceText = ref('机构知识库（mock）')
const chatBodyRef = ref<HTMLElement | null>(null)
const quickTips = ['入住需要什么材料？', '费用如何收取？', '有哪些护理项目？', '如何办理退住？']

// ------定义方法------
// 快速提问
const quickAsk = (tip: string) => {
  question.value = tip
  handleSend()
}

// 发送消息
const handleSend = async () => {
  const content = question.value.trim()
  if (!content || loading.value) {
    return
  }
  messages.value.push({ role: 'user', content })
  question.value = ''
  loading.value = true
  scrollToBottom()
  try {
    const res: any = await aiChat({ question: content })
    const data = res?.data || {}
    messages.value.push({
      role: 'assistant',
      content: data.answer || '抱歉，暂时无法回答该问题，请稍后再试。',
      source: data.source || 'mock'
    })
    if (data.source === 'dashscope') {
      sourceText.value = '大模型（dashscope）'
    }
  } catch (error) {
    MessagePlugin.error('智能助手服务异常，请稍后再试')
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

// 滚动到底部
const scrollToBottom = () => {
  nextTick(() => {
    if (chatBodyRef.value) {
      chatBodyRef.value.scrollTop = chatBodyRef.value.scrollHeight
    }
  })
}
</script>

<style scoped lang="less">
.ai-assistant {
  padding: 16px;
  height: calc(100vh - 120px);
  box-sizing: border-box;

  .chat-card {
    height: 100%;
    display: flex;
    flex-direction: column;

    :deep(.t-card__body) {
      flex: 1;
      display: flex;
      flex-direction: column;
      overflow: hidden;
    }
  }

  .chat-title {
    display: flex;
    align-items: center;
    gap: 8px;

    .title-icon {
      font-size: 20px;
    }
  }

  .chat-subtitle {
    font-size: 12px;
    color: var(--color-bk9);
  }

  .chat-body {
    flex: 1;
    overflow-y: auto;
    padding: 16px;
    background: var(--color-surface-subtle);
    border-radius: var(--radius-md);
  }

  .chat-empty {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    height: 100%;
    color: var(--color-bk9);

    .empty-icon {
      font-size: 48px;
      margin-bottom: 12px;
    }

    .empty-text {
      font-size: 14px;
      margin-bottom: 16px;
    }

    .empty-tips {
      display: flex;
      flex-wrap: wrap;
      gap: 8px;
      justify-content: center;

      .tip-item {
        padding: 6px 12px;
        background: var(--color-white);
        border: 1px solid var(--color-border);
        border-radius: var(--radius-lg);
        font-size: 12px;
        cursor: pointer;

        &:hover {
          border-color: var(--td-brand-color);
          color: var(--td-brand-color);
        }
      }
    }
  }

  .chat-msg {
    display: flex;
    margin-bottom: 16px;

    &.msg-user {
      flex-direction: row-reverse;

      .msg-bubble {
        background: var(--td-brand-color);
        color: var(--color-white);
      }

      .msg-avatar {
        background: var(--td-brand-color-2);
      }
    }

    .msg-avatar {
      width: 32px;
      height: 32px;
      border-radius: 50%;
      background: var(--color-border);
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 14px;
      flex-shrink: 0;
      margin: 0 8px;
    }

    .msg-content {
      max-width: 70%;

      .msg-bubble {
        padding: 10px 14px;
        background: var(--color-white);
        border-radius: var(--radius-md);
        font-size: 14px;
        line-height: 1.6;
        white-space: pre-wrap;
        word-break: break-all;
      }

      .msg-source {
        font-size: 12px;
        color: var(--color-bk9);
        margin-top: 4px;
      }
    }
  }

  .chat-input {
    display: flex;
    gap: 12px;
    padding: 12px 0 0;
    align-items: flex-end;

    :deep(.t-textarea) {
      flex: 1;
    }

    .send-btn {
      width: 88px;
    }
  }
}
</style>
