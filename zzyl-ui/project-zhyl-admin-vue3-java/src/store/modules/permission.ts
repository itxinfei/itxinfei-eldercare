import { defineStore } from 'pinia'
import { RouteRecordRaw } from 'vue-router'
import router, { asyncRouterList } from '@/router'
import { store, useUserStore } from '@/store'
import { routerFormat } from '@/utils'

function filterPermissionsRouters(
  routes: Array<RouteRecordRaw>,
  roles: Array<unknown>
) {
  const res = []
  const removeRoutes = []
  routes.forEach((route) => {
    const children = []
    route.children?.forEach((childRouter) => {
      const roleCode = childRouter.meta?.roleCode || childRouter.name
      if (roles.indexOf(roleCode) !== -1) {
        children.push(childRouter)
      } else {
        removeRoutes.push(childRouter)
      }
    })
    if (children.length > 0) {
      route.children = children
      res.push(route)
    }
  })
  return { accessedRouters: res, removeRoutes }
}

export const usePermissionStore = defineStore('permission', {
  state: () => ({
    whiteListRouters: ['/login'],
    routers: [], // 静态路由
    dynamic: [], // 动态路由
    removeRoutes: [],
    childrenRoutes: [] // 左侧子菜单路由
  }),
  actions: {
    // 用于style风格中的tooMany当页面刷新时， 左侧菜单数据保存,并且将路由的二级路由带parent字段的整合到parent对应的二级路由中作为三级路由
    initCurrentRoutes() {
      // 动态路由(动态路由配置时需要保证菜单路径和本地路由路径统一)
      // const dynamicChildrenRoutes = this.dynamic.filter((item) =>
      //   window.location.hash.includes(item.path)
      // )
      // // 判断是三级路由还是二级路由

      // const haveThirdBySecond = [] // 拥有三级路由的二级路由
      // dynamicChildrenRoutes.forEach((item) => {
      //   if (item.children?.length) {
      //     item.children.forEach((item1) => {
      //       if (item1.children?.length) haveThirdBySecond.push(item1)
      //       // console.log(item1, 'item1')
      //     })
      //   }
      // })
      // const arr = [] // 把拥有三级路由的二级路由的中的children全部平铺出来
      // haveThirdBySecond.forEach((item) => {
      //   if (item.children?.length) {
      //     item.children.forEach((item1) => {
      //       arr.push(item1)
      //     })
      //   }
      //   arr.push(item)
      // })
      // // 静态路由
      // const childrenRoutes = this.routers.filter((item) =>
      //   window.location.hash.includes(item.path)
      // )
      // const result = [] // 将最后得出的arr与静态路由映射并取值
      // let currentRoutes = childrenRoutes.length
      //   ? childrenRoutes[0].children
      //   : []

      // if (!haveThirdBySecond.length) {
      //   // const noThird = []
      //   currentRoutes.filter((item) => {
      //     dynamicChildrenRoutes[0]?.children.filter((item1) => {
      //       if (item.meta.title === item1.name) {
      //         result.push(item)
      //       }
      //     })
      //   })
      // } else {
      //   currentRoutes.filter((item) => {
      //     arr.filter((item1) => {
      //       if (item.meta.title === item1.name) {
      //         result.push(item)
      //       }
      //     })
      //   })
      // }
      // currentRoutes = result
      //    // 静态路由
      const childrenRoutes = this.routers.filter((item) =>
        window.location.hash.includes(item.path)
      )
      const currentRoutes = childrenRoutes.length
        ? childrenRoutes[0].children
        : []

      const haveParent = currentRoutes.filter((item) => item.parent)
      const noHaveParent = currentRoutes.filter((item) => !item.parent)
      haveParent.forEach((item) => {
        noHaveParent.forEach((item1) => {
          if (item1.name === item.parent) {
            if (
              item1.children &&
              !item1.children.filter((item2) => item2.name === item.name).length
            ) {
              item1.children.push(item)
            } else {
              item1.children = [{ ...item }]
            }
          }
        })
      })
      this.childrenRoutes = noHaveParent
    },
    // 根据后端菜单（/resource/menus 返回的树）动态过滤本地路由
    // 修改点：原实现接收 roles 且硬编码 roles.includes('all') 全量放行，任何登录用户可见全部菜单。
    // 现改为无参：以登录时已存入 this.dynamic 的后端菜单树为准，仅保留菜单中存在的本地路由；
    // 兼容旧调用（传 roles 时忽略，persist 恢复走 userStore.roles 分支）。
    async initRoutes(_roles?: Array<unknown>) {
      const routeStore = useUserStore()
      // 后端菜单树：Login.vue 登录成功后 setRouters(res.data) 存入；persist 恢复时兜底取 userStore.roles
      const menuTree: Array<any> =
        (this.dynamic && this.dynamic.length ? this.dynamic : routeStore.roles) || []
      // 收集后端菜单树中全部叶子（type=C 菜单）的完整路径，用于与本地路由 path 匹配
      const menuPaths = new Set<string>()
      const collect = (nodes: Array<any>, parentPath = '') => {
        nodes.forEach((node: any) => {
          const nodePath = node && node.path ? node.path : ''
          // 本地路由 path 形如 /video/device；后端菜单 path 可能带 / 前缀，统一拼接后归一化
          const fullPath = nodePath.startsWith('/')
            ? nodePath
            : parentPath
              ? `${parentPath}/${nodePath}`
              : nodePath
          if (node.type === 'C' || (!node.children || !node.children.length)) {
            menuPaths.add(fullPath)
          }
          if (node.children && node.children.length) {
            collect(node.children, fullPath)
          }
        })
      }
      collect(menuTree)

      // 本地静态路由（含 component 映射）按后端菜单过滤
      let accessedRouters: Array<RouteRecordRaw> = []
      const removeRoutes: Array<RouteRecordRaw> = []
      asyncRouterList.forEach((route) => {
        // 有子路由：子路由 path 拼接父 path 与菜单匹配；全部不匹配则整个模块移除
        if (route.children && route.children.length) {
          const keptChildren = route.children.filter((child: any) => {
            const childPath = child.path
            const fullPath = childPath.startsWith('/')
              ? childPath
              : `${route.path}/${childPath}`
            return menuPaths.has(fullPath)
          })
          if (keptChildren.length > 0) {
            accessedRouters.push({ ...route, children: keptChildren })
          } else {
            removeRoutes.push(route)
          }
        } else {
          // 单页路由：path 直接匹配
          if (menuPaths.has(route.path)) {
            accessedRouters.push(route)
          } else {
            removeRoutes.push(route)
          }
        }
      })

      this.routers = accessedRouters
      this.removeRoutes = removeRoutes

      removeRoutes.forEach((item: RouteRecordRaw) => {
        if (router.hasRoute(item.name)) {
          router.removeRoute(item.name)
        }
      })
    },
    async restore() {
      this.removeRoutes.forEach((item: RouteRecordRaw) => {
        router.addRoute(item)
      })
    },
    setRouters(data: any) {
      this.dynamic = data
    }
  },
  persist: true
})

export function getPermissionStore() {
  return usePermissionStore(store)
}
