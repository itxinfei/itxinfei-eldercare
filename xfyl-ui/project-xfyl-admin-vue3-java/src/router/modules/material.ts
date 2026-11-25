import Layout from '@/layouts/index.vue'

// 物资与仓库（FR-3.19.01 / 14.5.87）
// 菜单由后端菜单树控制：需在 sys_resource 配置
//   /material/category、/material/supplier、/material/index（见 docs/sql/material_menu.sql）
export default [
  {
    path: '/material',
    name: 'material',
    component: Layout,
    redirect: '/material/index',
    meta: {
      title: '物资与仓库',
      icon: '#'
    },
    children: [
      {
        path: 'category',
        name: 'materialCategory',
        component: () => import('@/pages/material/category.vue'),
        meta: {
          title: '物资分类'
        }
      },
      {
        path: 'supplier',
        name: 'materialSupplier',
        component: () => import('@/pages/material/supplier.vue'),
        meta: {
          title: '供应商'
        }
      },
      {
        path: 'index',
        name: 'materialIndex',
        component: () => import('@/pages/material/index.vue'),
        meta: {
          title: '物资档案'
        }
      }
    ]
  }
]
