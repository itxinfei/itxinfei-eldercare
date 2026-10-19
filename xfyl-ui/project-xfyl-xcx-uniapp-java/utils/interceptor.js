// 页面白名单，不受拦截
const whiteList = [
	'/pages/login/index',
	'/pages/index/index',
	'/pages/my/index'
]
function hasPermission (url) {
    // 修改点：原实现在模块顶层读取一次 token 快照，登录后变量不更新、退出后仍是旧值，
    // 导致页面级鉴权拦截完全失效。现改为每次调用时实时读取，保证登录态变化即时生效。
    const token = uni.getStorageSync('token')
    if(whiteList.indexOf(url) !== -1 || token!=='') {
        return true
    }
    return false
}
uni.addInterceptor('navigateTo', {
    // 页面跳转前进行拦截, invoke根据返回值进行判断是否继续执行跳转
    invoke (e) {
        if(!hasPermission(e.url)){
            uni.reLaunch({
                url: '/pages/login/index'
            })
            return false
        }
        return true
    },
    success (e) {
		
    }
})
let list = ["navigateTo", "redirectTo", "reLaunch", "switchTab"];
list.forEach(item => {
	uni.addInterceptor(item, {
		invoke (e) {
		}
	})
})
// uni.addInterceptor("switchTab", {
//   // tabbar页面跳转前进行拦截
//   invoke(e) {
//     if (!hasPermission(e.url)) {
//       uni.reLaunch({
//         url: "/pages/login/index",
//       });
//       return false;
//     }
//     return true;
//   },
//   success(e) {
//   },
// });