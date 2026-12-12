import Layout from '@/layouts/index.vue'
import ComplianceIcon from '@/assets/test-img/icon_menu_shuju.svg'

// 合规监管（14.5 FR-3.30.01 / FR-3.30.02 / FR-3.30.06 / FR-3.30.07 / FR-3.30.10）
// 拍板：新建一级目录「合规监管」（FR-3.30 菜单归属 Q=a）
// 菜单由后端菜单树控制：
//   安全巡查 > 巡查计划 / 逾期清单
//   隐患判定 > 要素库 / 核查记录
//   /compliance、/compliance/assessment/index、/compliance/assessment/review、
//   /compliance/patrol/index、/compliance/patrol/overdue、
//   /compliance/hazard/element、/compliance/hazard/record
//   膳食配餐 > 配餐计划 / 执行记录
//   /compliance/meal/plan、/compliance/meal/record
//   （见 docs/sql/fr330_assessment.sql、fr33006_patrol.sql、fr33007_hazard.sql、fr33010_meal.sql）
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
      },
      {
        path: 'patrol/index',
        name: 'compliancePatrolIndex',
        component: () => import('@/pages/compliance/patrol/index.vue'),
        meta: { title: '巡查计划' }
      },
      {
        path: 'patrol/overdue',
        name: 'compliancePatrolOverdue',
        component: () => import('@/pages/compliance/patrol/overdue.vue'),
        meta: { title: '逾期清单' }
      },
      {
        path: 'hazard/element',
        name: 'complianceHazardElement',
        component: () => import('@/pages/compliance/hazard/element.vue'),
        meta: { title: '隐患要素库' }
      },
      {
        path: 'hazard/record',
        name: 'complianceHazardRecord',
        component: () => import('@/pages/compliance/hazard/record.vue'),
        meta: { title: '隐患核查记录' }
      },
      {
        path: 'meal/plan',
        name: 'complianceMealPlan',
        component: () => import('@/pages/compliance/meal/plan.vue'),
        meta: { title: '配餐计划' }
      },
      {
        path: 'meal/record',
        name: 'complianceMealRecord',
        component: () => import('@/pages/compliance/meal/record.vue'),
        meta: { title: '执行记录' }
      }
    ]
  }
]
