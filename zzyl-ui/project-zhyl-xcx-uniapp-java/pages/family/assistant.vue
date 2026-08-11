<!-- AI 智能助手（家属端） -->
<template>
  <view class="pageCon appList aiAssistant">
    <!-- 标题 -->
    <NavBar title="智能助手" :isShowBack="false"></NavBar>
    <!-- end -->
    <view :style="{ paddingTop: capsuleBottom + 'px' }" class="chatWrap">
      <scroll-view scroll-y class="chatBody" :scroll-top="scrollTop">
        <view v-if="messages.length === 0" class="chatEmpty">
          <text class="emptyIcon">🤖</text>
          <text class="emptyText">您好，我是中州养老院智能助手，\n请问有什么可以帮您？</text>
          <view class="quickTips">
            <view v-for="(tip, index) in quickTips" :key="index" class="tipItem" @click="quickAsk(tip)">
              {{ tip }}
            </view>
          </view>
        </view>
        <view
          v-for="(item, index) in messages"
          :key="index"
          class="msgRow"
          :class="item.role === 'user' ? 'msgUser' : 'msgAssistant'"
        >
          <view class="avatar">{{ item.role === 'user' ? '我' : '🤖' }}</view>
          <view class="bubble">{{ item.content }}</view>
        </view>
        <view v-if="loading" class="msgRow msgAssistant">
          <view class="avatar">🤖</view>
          <view class="bubble">正在思考中...</view>
        </view>
      </scroll-view>
      <view class="inputBar">
        <input v-model="question" class="inputBox" confirm-type="send" placeholder="请输入您的问题" @confirm="handleSend" />
        <button class="sendBtn" :disabled="loading" @click="handleSend">发送</button>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref, nextTick } from 'vue';
import { onLoad } from '@dcloudio/uni-app';
import { tostTip } from '@/utils/index.js';
import { aiChat } from '@/pages/api/ai.js';

// ------定义变量------
const messages = ref([]); // 对话记录
const question = ref(''); // 提问内容
const loading = ref(false); // 加载中
const scrollTop = ref(0); // 滚动位置
let capsuleBottom = ref(0);
const quickTips = ['入住需要什么材料？', '费用如何收取？', '有哪些护理项目？', '如何办理退住？'];

onLoad(() => {
  uni.getSystemInfo({
    success: (res) => {
      capsuleBottom.value = uni.getMenuButtonBoundingClientRect().bottom + 18;
    },
  });
});

// ------定义方法------
// 快速提问
const quickAsk = (tip) => {
  question.value = tip;
  handleSend();
};

// 发送消息
const handleSend = async () => {
  const content = (question.value || '').trim();
  if (!content || loading.value) {
    return;
  }
  messages.value.push({ role: 'user', content });
  question.value = '';
  loading.value = true;
  scrollToBottom();
  try {
    const res = await aiChat({ question: content });
    const data = (res && res.data) || {};
    messages.value.push({
      role: 'assistant',
      content: data.answer || '抱歉，暂时无法回答该问题，请稍后再试。',
    });
  } catch (error) {
    tostTip('智能助手服务异常，请稍后再试');
  } finally {
    loading.value = false;
    scrollToBottom();
  }
};

// 滚动到底部
const scrollToBottom = () => {
  nextTick(() => {
    scrollTop.value = messages.value.length * 200;
  });
};
</script>

<style scoped lang="scss">
.aiAssistant {
  .chatWrap {
    display: flex;
    flex-direction: column;
    height: calc(100vh - 88rpx);

    .chatBody {
      flex: 1;
      padding: 24rpx;
      box-sizing: border-box;

      .chatEmpty {
        display: flex;
        flex-direction: column;
        align-items: center;
        margin-top: 160rpx;

        .emptyIcon {
          font-size: 96rpx;
          margin-bottom: 24rpx;
        }

        .emptyText {
          font-size: 28rpx;
          color: #999;
          text-align: center;
          line-height: 1.6;
          white-space: pre-line;
        }

        .quickTips {
          display: flex;
          flex-wrap: wrap;
          justify-content: center;
          margin-top: 32rpx;

          .tipItem {
            padding: 12rpx 24rpx;
            background: #fff;
            border: 1rpx solid #e5e5e5;
            border-radius: 32rpx;
            font-size: 24rpx;
            color: #666;
            margin: 0 12rpx 16rpx;
          }
        }
      }

      .msgRow {
        display: flex;
        margin-bottom: 24rpx;

        .avatar {
          width: 64rpx;
          height: 64rpx;
          border-radius: 50%;
          background: #f2f3f5;
          display: flex;
          align-items: center;
          justify-content: center;
          font-size: 28rpx;
          flex-shrink: 0;
          margin-right: 16rpx;
        }

        .bubble {
          max-width: 70%;
          padding: 16rpx 24rpx;
          background: #fff;
          border-radius: 16rpx;
          font-size: 28rpx;
          line-height: 1.6;
          white-space: pre-wrap;
          word-break: break-all;
        }

        &.msgUser {
          flex-direction: row-reverse;

          .avatar {
            margin-right: 0;
            margin-left: 16rpx;
            background: #e8f3ff;
          }

          .bubble {
            background: #1677ff;
            color: #fff;
          }
        }
      }
    }

    .inputBar {
      display: flex;
      align-items: center;
      padding: 16rpx 24rpx;
      background: #fff;
      border-top: 1rpx solid #f0f0f0;

      .inputBox {
        flex: 1;
        height: 72rpx;
        background: #f7f8fa;
        border-radius: 36rpx;
        padding: 0 24rpx;
        font-size: 28rpx;
      }

      .sendBtn {
        width: 140rpx;
        height: 72rpx;
        line-height: 72rpx;
        margin-left: 16rpx;
        background: #1677ff;
        color: #fff;
        font-size: 28rpx;
        border-radius: 36rpx;
        padding: 0;
      }
    }
  }
}
</style>
