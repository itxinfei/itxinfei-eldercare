import Layout from '@/layouts/index.vue'
import DiningIcon from '@/assets/test-img/icon_menu_shuju.svg'

export default [
  {
    path: '/dining',
    component: Layout,
    redirect: '/dining/dish',
    name: 'dining',
    meta: { title: '餐饮管理', icon: DiningIcon },
    children: [
      {
        path: 'dish',
        name: 'DiningDish',
        component: () => import('@/pages/dining/dish/index.vue'),
        meta: { title: '菜品管理' }
      },
      {
        path: 'package',
        name: 'DiningPackage',
        component: () => import('@/pages/dining/package/index.vue'),
        meta: { title: '套餐管理' }
      },
      {
        path: 'order',
        name: 'DiningOrder',
        component: () => import('@/pages/dining/order/index.vue'),
        meta: { title: '点餐管理' }
      }
    ]
  }
]
