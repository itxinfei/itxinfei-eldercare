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
      }
    ]
  }
]
