import {
  useRoute,
  createRouter,
  createWebHashHistory,
  RouteRecordRaw
} from 'vue-router'
import uniq from 'lodash/uniq'
// 去重

// 自动导入modules文件夹下所有ts文件
// @ts-expect-error Vite 8 glob types bug
const modules = import.meta.glob('./modules/**/*.ts', { eager: true }) as Record<string, any>
// 路由暂存
const routeModuleList: Array<RouteRecordRaw> = []

Object.keys(modules).forEach((key) => {
  const mod = modules[key].default || {}
  const modList = Array.isArray(mod) ? [...mod] : [mod]
  routeModuleList.push(...modList)
})

// 关于单层路由，meta 中设置 { single: true } 即可为单层路由，{ hidden: true } 即可在侧边栏隐藏该路由

// 存放动态路由
export const asyncRouterList: Array<RouteRecordRaw> = [...routeModuleList]
// 存放固定的路由
const defaultRouterList: Array<RouteRecordRaw> = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/pages/login/index.vue')
  },
  {
    path: '/',
    redirect: '/dashboard/base'
  },
  {
    // 兜底路由：原实现 redirect('/result/404')，但 result 缺省页路由整体未注册（others.ts 已注释），
    // 导致 /result/404 再次命中本兜底，无限重定向直至栈溢出（Maximum call stack size exceeded）。
    // 改为直接渲染 404 页面。
    path: '/:w+',
    name: '404Page',
    component: () => import('@/pages/default/404.vue')
  }
]
// 所有路由合并
export const allRoutes = [...defaultRouterList, ...asyncRouterList]

// 过滤一个铺平的路由数组
export const getRoutesExpanded = () => {
  const expandedRoutes: string[] = []

  allRoutes.forEach((item) => {
    if (item.meta && item.meta.expanded) {
      expandedRoutes.push(item.path)
    }
    if (item.children && item.children.length > 0) {
      item.children
        .filter((child) => child.meta && child.meta.expanded)
        .forEach((child: RouteRecordRaw) => {
          expandedRoutes.push(item.path)
          expandedRoutes.push(`${item.path}/${child.path}`)
        })
    }
  })
  return uniq(expandedRoutes)
}

export const getActive = (maxLevel = 3): string => {
  const route = useRoute()
  if (!route.path) {
    return ''
  }
  return route.path
    .split('/')
    .filter((_item: string, index: number) => index <= maxLevel && index > 0)
    .map((item: string) => `/${item}`)
    .join('')
}
const router = createRouter({
  history: createWebHashHistory(),
  routes: allRoutes,
  scrollBehavior() {
    return {
      el: '#app',
      top: 0,
      behavior: 'smooth'
    }
  }
})

export default router
