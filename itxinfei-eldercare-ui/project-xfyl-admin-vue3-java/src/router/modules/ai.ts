import Layout from '@/layouts/index.vue'
import AiIcon from '@/assets/test-img/icon_menu_zj.svg'

export default [
  {
    path: '/ai',
    component: Layout,
    redirect: '/ai/assistant',
    name: 'ai',
    meta: { title: 'AI 智能助手', icon: AiIcon },
    children: [
      {
        path: 'assistant',
        name: 'AiAssistant',
        component: () => import('@/pages/ai/assistant/index.vue'),
        meta: { title: '智能问答' }
      },
      {
        path: 'knowledge',
        name: 'AiKnowledge',
        component: () => import('@/pages/ai/knowledge/index.vue'),
        meta: { title: '知识库管理' }
      },
      // 对话式 BI（FR-3.26.01）：与智能助手同属 /ai 一级菜单
      {
        path: 'bi',
        name: 'AiBi',
        component: () => import('@/pages/ai/bi/index.vue'),
        meta: { title: '对话式BI' }
      }
    ]
  }
]
