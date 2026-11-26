import Layout from '@/layouts/index.vue'
import ComplianceIcon from '@/assets/test-img/icon_menu_shuju.svg'

// 合规监管（14.5 FR-3.30.01 / FR-3.30.02）
// 拍板：新建一级目录「合规监管」（FR-3.30 菜单归属 Q=a）
// 菜单由后端菜单树控制：合规监管 > 能力评估 > 评估台账 / 复评计划
//   /compliance、/compliance/assessment/index、/compliance/assessment/review
//   （见 docs/sql/fr330_assessment.sql 第 7 节）
// 子路由 path 为相对路径，与父级 /compliance 拼接后即完整菜单路径
export default [
  {
    path: '/compliance',
    component: Layout,
    redirect: '/compliance/assessment/index',
    name: 'compliance',
    meta: { title: '合规监管', icon: ComplianceIcon },
    children: [
      {
        path: 'assessment/index',
        name: 'complianceAssessmentIndex',
        component: () => import('@/pages/compliance/assessment/index.vue'),
        meta: { title: '评估台账' }
      },
      {
        path: 'assessment/review',
        name: 'complianceAssessmentReview',
        component: () => import('@/pages/compliance/assessment/review.vue'),
        meta: { title: '复评计划' }
      }
    ]
  }
]
