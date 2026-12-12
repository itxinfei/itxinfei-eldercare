import Layout from '@/layouts/index.vue'
import MonitorIcon from '@/assets/test-img/icon_menu_cheliang.svg'

export default [
  {
    path: '/monitor',
    component: Layout,
    redirect: '/monitor/index',
    name: 'monitor',
    meta: { title: '系统监控', icon: MonitorIcon },
    children: [
      {
        path: 'index',
        name: 'MonitorIndex',
        component: () => import('@/pages/monitor/index.vue'),
        meta: { title: '监控面板' }
      },
      {
        path: 'safetyEvent',
        name: 'monitorSafetyEvent',
        component: () => import('@/pages/monitor/safetyEvent.vue'),
        meta: { title: '安全监测事件' }
      },
      {
        path: 'staffingCheck',
        name: 'monitorStaffingCheck',
        component: () => import('@/pages/monitor/staffingCheck.vue'),
        meta: { title: '配备校验' }
      }
    ]
  }
]
