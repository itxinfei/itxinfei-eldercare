import Layout from '@/layouts/index.vue'

// 物资与仓库（FR-3.19.01 / 14.5.87；FR-3.19.02 出入库）
// 菜单由后端菜单树控制：需在 sys_resource 配置
//   /material/category、/material/supplier、/material/index（见 docs/sql/material_menu.sql）
//   /material/warehouse、/material/location、/material/inbound、/material/outbound、/material/stock
//   （见 docs/sql/material_stock_menu.sql）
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
      },
      {
        path: 'warehouse',
        name: 'materialWarehouse',
        component: () => import('@/pages/material/warehouse.vue'),
        meta: {
          title: '仓库管理'
        }
      },
      {
        path: 'location',
        name: 'materialLocation',
        component: () => import('@/pages/material/location.vue'),
        meta: {
          title: '库位管理'
        }
      },
      {
        path: 'inbound',
        name: 'materialInbound',
        component: () => import('@/pages/material/inbound.vue'),
        meta: {
          title: '入库管理'
        }
      },
      {
        path: 'outbound',
        name: 'materialOutbound',
        component: () => import('@/pages/material/outbound.vue'),
        meta: {
          title: '出库管理'
        }
      },
      {
        path: 'stock',
        name: 'materialStock',
        component: () => import('@/pages/material/stock.vue'),
        meta: {
          title: '库存查询'
        }
      }
    ]
  }
]
