import Layout from '@/layouts/index.vue'

// 合同模板 / 合同续签（FR-3.20.01 / FR-3.20.02）
// 菜单由后端菜单树控制：需在 sys_resource 配置
//   /contract/template、/contract/renewal（见 docs/sql/contract_template_menu.sql）
export default [
  {
    path: '/contract',
    name: 'contract',
    component: Layout,
    redirect: '/contract/template',
    meta: {
      title: '合同管理',
      icon: '#'
    },
    children: [
      {
        path: 'template',
        name: 'contractTemplate',
        component: () => import('@/pages/contract/template.vue'),
        meta: {
          title: '合同模板'
        }
      },
      {
        path: 'renewal',
        name: 'contractRenewal',
        component: () => import('@/pages/contract/renewal.vue'),
        meta: {
          title: '合同续签'
        }
      }
    ]
  }
]
