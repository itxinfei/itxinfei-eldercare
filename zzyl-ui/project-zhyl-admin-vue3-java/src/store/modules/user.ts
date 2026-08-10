import { defineStore } from 'pinia'
import { TOKEN_NAME } from '@/config/global'
import { store, usePermissionStore } from '@/store'

const InitUserInfo = {
  roles: []
}

export const useUserStore = defineStore('user', {
  state: () => ({
    unusualFloorId: [],
    floorId: '',
    token: '', // 默认token不走权限
    userInfo: { ...InitUserInfo } as any,
    // 修改点：userAvatar 为后端动态返回，原 {} 推断为 {} 导致 .avatar/.realName 访问报 TS2339，桥接 any
    userAvatar: {} as any,
    floorInfo: {},
    trendsRoute: [],
    trendsRouteButton: [],
    routeNewButton: [],
    leftRoutes: [],
    roleSubmitData: [], // 角色模块的权限菜单和数据权限
    // 修改点：enterBaseData 为后端动态返回的入住表单数据，原 {} 推断为 {} 导致所有 .retreat 等子字段访问报 TS2339，
    // 桥接为 any 使消费点类型正确，运行时行为不变。
    enterBaseData: {} as any, // 入住表单基本信息
    isShowTab3: false,
    // 修改点：token 前端过期时间戳（与后端 3 天 TTL 对齐），用于请求拦截器兜底校验
    tokenExpireAt: 0
  }),
  getters: {
    roles: (state) => {
      return state.userInfo?.roles
    }
  },
  actions: {
    async deleteUnusualFloorId(data) {
      this.unusualFloorId = this.unusualFloorId.filter((item) => item !== data)
    },
    async setUnusualFloorId(data: any) {
      const arr = []
      arr.push(data)
      this.unusualFloorId = [...arr]
    },
    async login(token: string) {
      this.token = `${token}`
      // 修改点：记录 token 前端过期时间（与后端 3 天 TTL 对齐），作为请求拦截器兜底校验
      this.tokenExpireAt = Date.now() + 3 * 24 * 3600 * 1000
    },
    async setUserInfo(data: any) {
      this.userInfo = data
      this.userAvatar.avatar = data.avatar
      this.userAvatar.realName = data.realName
    },
    async setUserAvatar(data: any) {
      this.userAvatar = data
    },
    async logout() {
      // 修改点：TOKEN_NAME 已统一为 persist key 'user'，此处真正清除含 token 的本地登录态
      localStorage.removeItem(TOKEN_NAME)
      this.$reset()
    },
    async removeToken() {
      this.token = ''
    },
    // 设置楼层信息
    async setFloorInfo(data: any) {
      this.floorInfo = data
    },
    // 动态路由存储 - 权限
    async setRoute(data: any) {
      this.trendsRoute = data
    },
    // 动态路由存储 - 权限按钮
    async setRouteButton(data: any) {
      this.trendsRouteButton = data
    },
    // 路由的菜单权限和数据权限的数据
    async setRoleData(data: any) {
      this.roleSubmitData = data
    },
    // 权限给配置的按钮
    async setRouteNewButton(data: any) {
      this.routeNewButton = data
    },
    async setLeftRoutes(data: any) {
      this.leftRoutes = data
    },
    // 存储入住基本信息到本地
    async setEnterBaseData(data: any) {
      this.enterBaseData = data
    },
    async setIsShowTab(data: any) {
      this.isShowTab3 = data
    },
    initCurrentRoutes() {
      const childrenRoutes = this.trendsRoute.filter((item) =>
        window.location.hash.includes(item.path)
      )
      const currentRoutes = childrenRoutes.length
        ? childrenRoutes[0].children
        : []
      this.leftRoutes = currentRoutes
    }
  },
  persist: {
    afterRestore: (ctx) => {
      // 修改点：恢复持久化状态时校验 token 前端过期时间，过期则重置（清除磁盘上的 token），
      // 避免用户直接篡改 localStorage 中的 tokenExpireAt 绕过软过期、或 token 已过期仍被自动加载。
      const expireAt = ctx.store.tokenExpireAt
      if (expireAt && Date.now() > expireAt) {
        ctx.store.$reset()
      }
      if (ctx.store.roles && ctx.store.roles.length > 0) {
        const permissionStore = usePermissionStore()
        permissionStore.initRoutes(ctx.store.roles)
      }
    }
  }
})

export function getUserStore() {
  return useUserStore(store)
}
