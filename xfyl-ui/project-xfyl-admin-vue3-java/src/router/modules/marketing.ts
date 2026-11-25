import Layout from '@/layouts/index.vue'
import MarketingIcon from '@/assets/test-img/icon_menu_shuju.svg'

// 营销获客（FR-3.23.01 / 14.5.96 + FR-3.23.02 / 14.5.97）
export default [
  {
    path: '/marketing',
    component: Layout,
    redirect: '/marketing/lead',
    name: 'marketing',
    meta: { title: '营销获客', icon: MarketingIcon },
    children: [
      {
        path: 'lead',
        name: 'marketingLead',
        component: () => import('@/pages/marketing/lead.vue'),
        meta: { title: '意向客户' }
      },
      {
        path: 'bedReservation',
        name: 'marketingBedReservation',
        component: () => import('@/pages/marketing/bedReservation.vue'),
        meta: { title: '床位预定' }
      }
    ]
  }
]
