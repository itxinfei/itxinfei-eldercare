import Layout from '@/layouts/index.vue'
import HrIcon from '@/assets/test-img/icon_menu_zaizhu.svg'

// 员工人事（FR-3.24.01 / 14.5.100 + FR-3.24.02 / 14.5.101）
export default [
  {
    path: '/hr',
    component: Layout,
    redirect: '/hr/staff',
    name: 'hr',
    meta: { title: '员工人事', icon: HrIcon },
    children: [
      {
        path: 'staff',
        name: 'hrStaff',
        component: () => import('@/pages/hr/staff.vue'),
        meta: { title: '员工档案' }
      },
      {
        path: 'shift',
        name: 'hrShift',
        component: () => import('@/pages/hr/shift.vue'),
        meta: { title: '排班管理' }
      },
      {
        path: 'performance',
        name: 'hrPerformance',
        component: () => import('@/pages/hr/performance.vue'),
        meta: { title: '绩效考核' }
      },
      {
        path: 'training',
        name: 'hrTraining',
        component: () => import('@/pages/hr/training.vue'),
        meta: { title: '培训管理' }
      }
    ]
  }
]
