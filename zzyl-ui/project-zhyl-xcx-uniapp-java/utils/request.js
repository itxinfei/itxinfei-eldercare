import {
	baseUrl,
	notToLoginApiUrl
} from './env'
// 参数： url:请求地址  param：请求参数  method：请求方式 callBack：回调函数
export function request({
	url = '',
	params = {},
	method = 'GET'
}) {
	// uni.getStorage({
	// 	key: ''
	// })
	// 获取token
	const token = uni.getStorageSync('token')
	let header = {
		// 'Accept': 'application/json',
		'Access-Control-Allow-Origin': '*',
		'Content-Type': 'application/json;charset=UTF-8',
		'authorization': token
	}
	// let routes = getCurrentPages(); // 获取当前打开过的页面路由数组
	//     let curRoute = routes[routes.length - 1].route; //获取当前页面路由
	
	// if(curRoute==='pages/family/index'){
	// 	uni.navigateTo({
	// 		url: '/pages/login/index'
	// 	});
	// 	return false
	// }
	const requestRes = new Promise((resolve, reject) => {
		uni.request({
			url: baseUrl + url,
			data: params,
			header: header,
			method: method,
			success: (res) => {
				
				const {
					data
				} = res
				if (data.code == 0 || data.code == 200) {	
					resolve(res.data)
				} else {
					// 修改点：原实现先 resolve(res.data) 再 handleError，Promise 已 settle，
					// 业务回调拿到错误响应继续跑导致小程序白屏；且 401 跳转延迟 1s、500 分支被注释无提示。
					// 现改为：先 handleError（401 清 token 并立即跳登录、500/其他统一 toast），再 reject 错误响应，
					// 让业务侧 .catch 捕获，避免用错误数据继续渲染。
					handleError(res, reject, url)
					reject(res.data)
				}
			},
			fail: (err) => {
				const error = {
					data: {
						msg: err.data
					}
				}
				reject(error)
			}

		})
	})
	const handleError = (error, reject, url) => {
		var errorCode = error.data.code;
		if (errorCode == 401) {
			// 修改点：401 立即清登录态并跳转登录页，去除原 1s 延迟（延迟期间业务回调已用错误响应渲染导致白屏）
			uni.removeStorageSync('token');
			uni.removeStorageSync('nickName')
			if (!notToLoginApiUrl.includes(url)) {
				uni.reLaunch({
					url: '/pages/login/index'
				});
			}
		} else if (errorCode == 500) {
			// 修改点：恢复 500 统一错误提示（原分支被整段注释，服务器异常时用户无任何反馈）
			uni.showToast({
				title: (error.data && error.data.msg) ? error.data.msg : '服务器异常，请稍后重试',
				icon: 'none',
				duration: 3000
			});
		} else {
			uni.showToast({
				title: (error.data && error.data.msg) ? error.data.msg : '请求失败',
				icon: 'none',
				duration: 2000
			});
		}
	}
	return requestRes
}
