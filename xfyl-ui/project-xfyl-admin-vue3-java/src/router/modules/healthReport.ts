import Layout from '@/layouts/index.vue'
import HealthIcon from '@/assets/test-img/icon_menu_zj.svg'

// 健康报告（FR-3.26.02）：评估结论 → AI 报告 → 医生复核签署
export default [
  {
    path: '/health-report',
    component: Layout,
    redirect: '/health-report/index',
    name: 'healthReport',
    meta: { title: '健康报告', icon: HealthIcon },
    children: [
      {
        path: 'index',
        name: 'healthReportIndex',
        component: () => import('@/pages/health-report/index.vue'),
        meta: { title: '报告台账' }
      }
    ]
  }
]
