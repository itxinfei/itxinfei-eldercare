import Layout from '@/layouts/index.vue'
import ConfigIcon from '@/assets/test-img/icon-cwgl.svg'

// 运营配置中心（FR-3.21.01～05）
// 菜单由后端菜单树控制：需在菜单表中配置 /opsConfig/rule、/dict、/config、/audit
export default [
  {
    path: '/opsConfig',
    name: 'opsConfig',
    component: Layout,
    redirect: '/opsConfig/rule',
    meta: {
      title: '运营配置中心',
      icon: ConfigIcon
    },
    children: [
      {
        path: 'rule',
        name: 'opsConfigRule',
        component: () => import('@/pages/opsConfig/rule/index.vue'),
        meta: {
          title: '运营规则'
        }
      },
      {
        path: 'dict',
        name: 'opsConfigDict',
        component: () => import('@/pages/opsConfig/dict/index.vue'),
        meta: {
          title: '数据字典'
        }
      },
      {
        path: 'config',
        name: 'opsConfigConfig',
        component: () => import('@/pages/opsConfig/config/index.vue'),
        meta: {
          title: '系统参数'
        }
      },
      {
        path: 'audit',
        name: 'opsConfigAudit',
        component: () => import('@/pages/opsConfig/audit/index.vue'),
        meta: {
          title: '配置审计'
        }
      }
    ]
  }
]
