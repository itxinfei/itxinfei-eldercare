import Layout from '@/layouts/index.vue'

// 系统监控：操作日志 / 登录日志（FR-3.22.01 / FR-3.22.02）
// 菜单由后端菜单树控制：需在 sys_resource 配置
//   /audit/operationLog、/audit/loginLog（见 docs/sql/audit_menu.sql）
export default [
  {
    path: '/audit',
    name: 'audit',
    component: Layout,
    redirect: '/audit/operationLog',
    meta: {
      title: '系统监控',
      icon: '#'
    },
    children: [
      {
        path: 'operationLog',
        name: 'auditOperationLog',
        component: () => import('@/pages/audit/operationLog.vue'),
        meta: {
          title: '操作日志'
        }
      },
      {
        path: 'loginLog',
        name: 'auditLoginLog',
        component: () => import('@/pages/audit/loginLog.vue'),
        meta: {
          title: '登录日志'
        }
      }
    ]
  }
]
