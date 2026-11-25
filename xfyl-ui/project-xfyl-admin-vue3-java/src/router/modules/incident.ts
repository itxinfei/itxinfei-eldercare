import Layout from '@/layouts/index.vue'
import IncidentIcon from '@/assets/test-img/icon_menu_shuju.svg'

// 事故管理（FR-3.25.01 / 14.5.98 + FR-3.25.02 / 14.5.99）
export default [
  {
    path: '/incident',
    component: Layout,
    redirect: '/incident/index',
    name: 'incident',
    meta: { title: '事故管理', icon: IncidentIcon },
    children: [
      {
        path: 'index',
        name: 'incidentIndex',
        component: () => import('@/pages/incident/index.vue'),
        meta: { title: '事故台账' }
      }
    ]
  }
]
