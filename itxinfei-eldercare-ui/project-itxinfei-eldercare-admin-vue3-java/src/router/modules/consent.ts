import Layout from '@/layouts/index.vue'

// 个人信息授权（FR-3.28.01 / 14.5.106）
// 菜单由后端菜单树控制：需在 sys_resource 配置 /consent/index（见 docs/sql/consent_menu.sql）
export default [
  {
    path: '/consent',
    name: 'consent',
    component: Layout,
    redirect: '/consent/index',
    meta: {
      title: '个人信息授权',
      icon: '#'
    },
    children: [
      {
        path: 'index',
        name: 'consentIndex',
        component: () => import('@/pages/consent/index.vue'),
        meta: {
          title: '授权管理'
        }
      }
    ]
  }
]
