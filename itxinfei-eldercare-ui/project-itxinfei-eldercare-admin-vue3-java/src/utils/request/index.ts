// axios配置  可自行根据项目进行更改，只需更改该文件即可，其他文件可以不动
import axios from 'axios'
import isString from 'lodash/isString'
import merge from 'lodash/merge'
import type { AxiosTransform, CreateAxiosOptions } from './AxiosTransform'
import { VAxios } from './Axios'
import proxy from '@/config/proxy'
import { joinTimestamp, formatRequestDate, setObjToUrlParams } from './utils'
import router from '../../router/index'

const env = import.meta.env.MODE || 'development'
// 如果是mock模式 或 没启用直连代理 就不配置host 会走本地Mock拦截 或 Vite 代理
const host = env === 'mock' || !proxy.isRequestProxy ? '' : proxy[env].host

// 修改点：并发跳转登录去重标志（与 Axios.ts 中的 redirectingToLogin 同职责，避免重复导航告警）
let requestRedirecting = false

// 数据处理，方便区分多种处理方式
const transform: AxiosTransform = {
  // 处理请求数据。如果数据不是预期格式，可直接抛出错误
  transformRequestHook: (res, options) => {
    const { isTransformResponse, isReturnNativeResponse } = options

    // 如果204无内容直接返回
    const method = res.config.method?.toLowerCase()
    if (res.status === 204 || method === 'put' || method === 'patch') {
      return res
    }

    // 是否返回原生响应头 比如：需要获取响应头时使用该属性
    if (isReturnNativeResponse) {
      return res
    }
    // 不进行任何处理，直接返回
    // 用于页面代码可能需要直接获取code，data，message这些信息时开启

    if (!isTransformResponse) {
      return res.data
    }

    // 错误的时候返回
    const { data } = res
    if (!data) {
      throw new Error('请求接口错误')
    }

    //  这里 code为 后台统一的字段，需要在 types.ts内修改为项目自己的接口返回格式
    const { code } = data
    if (code === 500) {
      return data
    }
    // 这里逻辑可以根据项目进行修改
    const hasSuccess = data && code === 200
    if (hasSuccess) {
      return data
    }

    throw new Error(`请求接口错误, 错误码: ${code}`)
  },

  // 请求前处理配置
  beforeRequestHook: (config, options) => {
    const {
      apiUrl,
      isJoinPrefix,
      urlPrefix,
      joinParamsToUrl,
      formatDate,
      joinTime = true
    } = options
    // 添加接口前缀
    if (isJoinPrefix && urlPrefix && isString(urlPrefix)) {
      config.url = `${urlPrefix}${config.url}`
    }

    // 将baseUrl拼接
    if (apiUrl && isString(apiUrl)) {
      config.url = `${apiUrl}${config.url}`
    }
    const params = config.params || {}
    const data = config.data || false
    if (formatDate && data && !isString(data)) {
      formatRequestDate(data)
    }
    if (config.method?.toUpperCase() === 'GET') {
      if (!isString(params)) {
        // 给 get 请求加上时间戳参数，避免从缓存中拿数据。
        config.params = Object.assign(
          params || {},
          joinTimestamp(joinTime, false)
        )
      } else {
        // 兼容restful风格
        config.url = `${config.url + params}${joinTimestamp(joinTime, true)}`
        config.params = undefined
      }
    } else if (!isString(params)) {
      if (formatDate) {
        formatRequestDate(params)
      }
      if (
        Reflect.has(config, 'data') &&
        config.data &&
        (Object.keys(config.data).length > 0 || data instanceof FormData)
      ) {
        config.data = data
        config.params = params
      } else {
        // 非GET请求如果没有提供data，则将params视为data
        config.data = params
        config.params = undefined
      }
      if (joinParamsToUrl) {
        config.url = setObjToUrlParams(config.url as string, {
          ...config.params,
          ...config.data
        })
      }
    } else {
      // 兼容restful风格
      config.url += params
      config.params = undefined
    }
    return config
  },

  // 请求拦截器处理
  requestInterceptors: (config, options) => {
    const user = JSON.parse(localStorage.getItem('user') || '{}')
    // 修改点：未登录兜底中断不能把登录页自身也拦死，否则一旦本地登录态丢失/过期，
    // 用户在登录页也无法再登录（只能手动清 localStorage）。当前位于登录页时放行全部请求。
    const onLoginPage = router.currentRoute.value.path === '/login'
    // 修改点：前端 token 过期/缺失兜底校验。原实现只 push('/login') 但仍 return config 让请求照常发出
    // （带空 Authorization 头），后端返回 401 后无人处理。现改为直接中断请求（Promise.reject），
    // 并由模块级标志对并发跳转去重，避免大量 NavigationDuplicated 告警。
    if (
      !onLoginPage &&
      user &&
      user.tokenExpireAt &&
      Date.now() > user.tokenExpireAt
    ) {
      localStorage.removeItem('user')
      if (!requestRedirecting) {
        requestRedirecting = true
        router.push('/login')
        setTimeout(() => {
          requestRedirecting = false
        }, 1500)
      }
      throw new Error('token expired')
    }
    // 若没有token则返回登录页面并中断请求（登录页自身请求放行，见上）
    if (!onLoginPage && (!user || !user.token)) {
      if (!requestRedirecting) {
        requestRedirecting = true
        router.push('/login')
        setTimeout(() => {
          requestRedirecting = false
        }, 1500)
      }
      throw new Error('no token')
    }
    let token = ''
    if (user) token = user.token
    // 请求之前处理config
    if (token && (config as Recordable)?.requestOptions?.withToken !== false) {
      // jwt token
      ;(config as Recordable).headers.Authorization =
        options.authenticationScheme
          ? `${options.authenticationScheme} ${token}`
          : token
    }
    return config
  },

  // 响应拦截器处理
  responseInterceptors: (res) => {
    return res
  },

  // 响应错误处理
  responseInterceptorsCatch: (error: any) => {
    const { config } = error
    // 被主动取消（重复请求被新请求取代）不重试，直接拒绝；
    // 否则旧请求会在退避后被重新发送，抵消"取消旧请求"的防重意图。
    if (axios.isCancel(error) || error?.code === 'ERR_CANCELED') {
      return Promise.reject(error)
    }
    if (!config || !config.requestOptions.retry) return Promise.reject(error)

    config.retryCount = config.retryCount || 0

    if (config.retryCount >= config.requestOptions.retry.count)
      return Promise.reject(error)

    config.retryCount += 1

    const backoff = new Promise<any>((resolve) => {
      setTimeout(() => {
        resolve(config)
      }, config.requestOptions.retry.delay || 1)
    })
    // 修改点：原 return response 在 rejected 分支中为 undefined（死代码），重试实际从未发生；
    // 恢复 backoff 延时后重新发起请求（request 为 index.ts 导出的实例，闭包可引用）。
    return backoff.then((conf) => {
      return request.request(conf)
    })
  }
}

function createAxios(opt?: Partial<CreateAxiosOptions>) {
  return new VAxios(
    merge(
      <CreateAxiosOptions>{
        // https://developer.mozilla.org/en-US/docs/Web/HTTP/Authentication#authentication_schemes
        // 例如: authenticationScheme: 'Bearer'
        authenticationScheme: '',
        // 超时
        timeout: 10 * 1000,
        // 携带Cookie
        withCredentials: true,
        // 头信息
        headers: { 'Content-Type': 'application/json;charset=UTF-8' },
        // 数据处理方式
        transform,
        // 配置项，下面的选项都可以在独立的接口请求中覆盖
        requestOptions: {
          // 接口地址
          // apiUrl: host,
          apiUrl: host, // 'http://172.16.17.63:9995',
          // 是否自动添加接口前缀
          isJoinPrefix: true,
          // 接口前缀
          // 例如: https://www.baidu.com/api
          urlPrefix: '/api', // '/api',
          // urlPrefix: "",
          // 是否返回原生响应头 比如：需要获取响应头时使用该属性
          isReturnNativeResponse: false,
          // 需要对返回数据进行处理
          isTransformResponse: true,
          // post请求的时候添加参数到url
          joinParamsToUrl: false,
          // 格式化提交参数时间
          formatDate: true,
          // 是否加入时间戳
          joinTime: true,
          // 忽略重复请求
          ignoreRepeatRequest: true,
          // 是否携带token
          withToken: true,
          // 重试
          retry: {
            count: 3,
            delay: 1000
          }
        }
      },
      opt || {}
    )
  )
}
export const request = createAxios()
