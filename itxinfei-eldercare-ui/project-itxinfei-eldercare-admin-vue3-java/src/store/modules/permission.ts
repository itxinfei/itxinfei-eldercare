import { defineStore } from 'pinia'
import { RouteRecordRaw } from 'vue-router'
import router, { asyncRouterList } from '@/router'
import { store, useUserStore } from '@/store'
import { routerFormat } from '@/utils'

function filterPermissionsRouters(
  routes: Array<RouteRecordRaw>,
  roles: Array<unknown>
) {
  const res: RouteRecordRaw[] = []
  const removeRoutes: RouteRecordRaw[] = []
  routes.forEach((route) => {
    const children: RouteRecordRaw[] = []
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
    whiteListRouters: ['/login'] as string[],
    routers: [] as RouteRecordRaw[], // 静态路由
    dynamic: [] as RouteRecordRaw[], // 动态路由
    removeRoutes: [] as RouteRecordRaw[],
    childrenRoutes: [] as RouteRecordRaw[] // 左侧子菜单路由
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
    // 修复点：移除无 await 的 async _roles 参数未使用
    initRoutes(_roles?: Array<unknown>) {
      const routeStore = useUserStore()
      // 后端菜单树：Login.vue 登录成功后 setRouters(res.data) 存入；persist 恢复时兜底取 userStore.roles
      const menuTree: Array<any> =
        (this.dynamic && this.dynamic.length
          ? this.dynamic
          : routeStore.roles) || []
      // 匹配口径（唯一真源，改这里前先读）：
      // 后端菜单树的中间层是「分组别名」（如 /enterQuit/enter、/serve/hljh-1、/client/khxx），
      // 不是真实路由层级；真实页面路径只体现在叶子上。因此保留条件为两条，任一命中即可：
      //   1) 全路径相等：兼容扁平结构（marketing、compliance、material 等）；
      //   2) 模块 + 叶子末段：route.path 出现在叶子祖先链中，且 child.path == 叶子末段。
      // 反例：enterQuit 菜单为 /enterQuit/enter/enterManage，本地为 /enterQuit/enterManage，
      // 只用全路径相等会把整个模块误删（用户从菜单点进去只剩 404）。
      const normalize = (p: string) =>
        `/${p.split('/').filter(Boolean).join('/')}`
      const ancestorsOf = (fullPath: string): string[] => {
        const segs = fullPath.split('/').filter(Boolean)
        const out: string[] = []
        for (let i = 1; i <= segs.length; i++)
          out.push(`/${segs.slice(0, i).join('/')}`)
        return out
      }
      const menuPaths = new Set<string>()
      const leaves: Array<{ ancestors: string[]; base: string }> = []
      const collect = (nodes: Array<any>, parentPath = '') => {
        nodes.forEach((node: any) => {
          const nodePath = node && node.path ? node.path : ''
          // 本地路由 path 形如 /video/device；后端菜单 path 可能带 / 前缀，统一拼接后归一化
          let fullPath = nodePath
          if (!nodePath.startsWith('/') && parentPath) {
            fullPath = `${parentPath}/${nodePath}`
          }
          if (node.type === 'C' || !node.children || !node.children.length) {
            menuPaths.add(fullPath)
            leaves.push({
              ancestors: ancestorsOf(fullPath),
              base: nodePath.split('/').filter(Boolean).pop() || ''
            })
          }
          if (node.children && node.children.length) {
            collect(node.children, fullPath)
          }
        })
      }
      collect(menuTree)

      // 单条子路由是否保留：hidden 详情页随所属模块保留（列表页按钮要跳它们，不能因无菜单入口被删）
      const matchChild = (routePath: string, child: any) => {
        if (child.meta?.hidden) return true
        const childPath: string = child.path
        let fullPath = childPath
        if (!childPath.startsWith('/')) fullPath = `${routePath}/${childPath}`
        if (menuPaths.has(fullPath)) return true
        const base = childPath.split('/').filter(Boolean).pop() || ''
        const rp = normalize(routePath)
        return leaves.some((l) => l.base === base && l.ancestors.includes(rp))
      }

      // 本地静态路由（含 component 映射）按后端菜单过滤
      const accessedRouters: Array<RouteRecordRaw> = []
      const removeRoutes: Array<RouteRecordRaw> = []
      asyncRouterList.forEach((route) => {
        // 有子路由：子路由 path 拼接父 path 与菜单匹配；全部不匹配则整个模块移除
        if (route.children && route.children.length) {
          const keptChildren = route.children.filter((child: any) =>
            matchChild(route.path, child)
          )
          if (keptChildren.length > 0) {
            accessedRouters.push({ ...route, children: keptChildren })
          } else {
            removeRoutes.push(route)
          }
        } else {
          // 单页路由：全路径相等，或模块 + 叶子末段命中
          const base = route.path.split('/').filter(Boolean).pop() || ''
          const rp = normalize(route.path)
          if (
            menuPaths.has(route.path) ||
            leaves.some((l) => l.base === base && l.ancestors.includes(rp))
          ) {
            accessedRouters.push(route)
          } else {
            removeRoutes.push(route)
          }
        }
      })

      this.routers = accessedRouters
      this.removeRoutes = removeRoutes

      removeRoutes.forEach((item: RouteRecordRaw) => {
        const name = item.name
        if (name && router.hasRoute(name)) {
          router.removeRoute(name)
        }
      })
    },
    restore() {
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
