import axios, {
  AxiosRequestConfig,
  AxiosInstance,
  AxiosResponse,
  AxiosError
} from 'axios'
import { stringify } from 'qs'
import isFunction from 'lodash/isFunction'
import cloneDeep from 'lodash/cloneDeep'
import { toRaw } from 'vue'
import { MessagePlugin, DialogPlugin } from 'tdesign-vue-next'
// import { useRouter } from 'vue-router'
import router from '../../router'
import { useSettingStore } from '@/store'
import { CreateAxiosOptions } from './AxiosTransform'
import { AxiosCanceler } from './AxiosCancel'
import { AxiosRequestConfigRetry, RequestOptions, Result } from '@/types/axios'
import { getUrlParams, uuid, cloneParams } from '@/utils/index'
import { TOKEN_NAME } from '@/config/global'

// 修改点：并发 401 去重标志，避免同一时刻多个接口同时 401 时重复弹窗、重复跳登录
let redirectingToLogin = false
// Axios模块
export class VAxios {
  // axios句柄
  private instance: AxiosInstance

  // axios选项
  private readonly options: CreateAxiosOptions

  constructor(options: CreateAxiosOptions) {
    this.options = options
    this.instance = axios.create(options)
    this.setupInterceptors()
  }

  // 创建axios句柄
  private createAxios(config: CreateAxiosOptions): void {
    this.instance = axios.create(config)
  }

  // 获取数据处理
  private getTransform() {
    const { transform } = this.options
    return transform
  }

  // 获取句柄
  getAxios(): AxiosInstance {
    return this.instance
  }

  // 配置 axios
  configAxios(config: CreateAxiosOptions) {
    if (!this.instance) {
      return
    }
    this.createAxios(config)
  }

  // 设置通用头信息
  setHeader(headers: Record<string, string>): void {
    if (!this.instance) {
      return
    }
    Object.assign(this.instance.defaults.headers, headers)
  }

  // 设置拦截器
  private setupInterceptors() {
    const transform = this.getTransform()
    if (!transform) {
      return
    }
    const {
      requestInterceptors,
      requestInterceptorsCatch,
      responseInterceptors,
      responseInterceptorsCatch
    } = transform
    const axiosCanceler = new AxiosCanceler()

    // 请求配置处理
    this.instance.interceptors.request.use((config: any) => {
      if (requestInterceptors && isFunction(requestInterceptors)) {
        config = requestInterceptors(config, this.options)
      }

      // get请求参数处理, 解决空格转化为+的Bug
      if (config.method === 'get') {
        let params = '?'
        for (const key in config.params) {
          const value = config.params[key]
          // 空值（undefined/null/空串）不下发：列表页筛选未填时通常传 undefined，
          // 直接拼会把字面量 "undefined" 发给后端，导致 DATE 等类型转换报错、接口 500。
          if (value === undefined || value === null || value === '') continue
          params += `${key}=${value}&`
        }
        params = params.slice(0, -1)
        config.url += params
        config.params = ''
      }

      // 在查询参数（GET 含防缓存时间戳）拼入 URL 之后再登记：
      // 1) 与响应阶段 res.config 算出同一 key，请求结束能正确移除，不再在 pendingMap 残留；
      // 2) 不同查询参数的 GET 因此拥有不同 key，并发时不会互相取消（原登记在拼参数之前，
      //    仅按 method+url 判定，快速翻页/搜索会把前一个在途请求误杀掉）。
      axiosCanceler.addPending(config)
      return config
    }, undefined)

    // 请求错误处理
    if (requestInterceptorsCatch && isFunction(requestInterceptorsCatch)) {
      this.instance.interceptors.request.use(
        undefined,
        requestInterceptorsCatch
      )
    }

    // 响应结果处理
    this.instance.interceptors.response.use((res: AxiosResponse) => {
      if (res) axiosCanceler.removePending(res.config)
      if (responseInterceptors && isFunction(responseInterceptors)) {
        res = responseInterceptors(res)
      }
      return res
    }, undefined)

    // 响应异常（网络错误/超时/5xx/被取消）时也尝试清理登记。
    // removePending 带令牌归属校验：被新请求取消的旧请求，其令牌已不是当前登记项，不会误删新请求；
    // 注册在业务重试拦截器之前，确保重试前旧登记已释放，重试请求可重新登记。
    this.instance.interceptors.response.use(undefined, (error: any) => {
      if (error?.config) {
        axiosCanceler.removePending(error.config)
      }
      return Promise.reject(error)
    })

    // 响应错误处理
    if (responseInterceptorsCatch && isFunction(responseInterceptorsCatch)) {
      this.instance.interceptors.response.use(
        undefined,
        responseInterceptorsCatch
      )
    }
  }

  // 支持Form Data
  supportFormData(config: AxiosRequestConfig) {
    const headers = config.headers || this.options.headers
    const contentType = headers?.['Content-Type'] || headers?.['content-type']

    if (
      contentType !== 'application/x-www-form-urlencoded;charset=UTF-8' ||
      !Reflect.has(config, 'data') ||
      config.method?.toUpperCase() === 'GET'
    ) {
      return config
    }

    return {
      ...config,
      data: stringify(config.data, { arrayFormat: 'brackets' })
    }
  }

  get<T = any>(
    config: AxiosRequestConfig,
    options?: RequestOptions
  ): Promise<T> {
    return this.request({ ...config, method: 'GET' }, options)
  }

  post<T = any>(
    config: AxiosRequestConfig,
    options?: RequestOptions
  ): Promise<T> {
    return this.request({ ...config, method: 'POST' }, options)
  }

  put<T = any>(
    config: AxiosRequestConfig,
    options?: RequestOptions
  ): Promise<T> {
    return this.request({ ...config, method: 'PUT' }, options)
  }

  delete<T = any>(
    config: AxiosRequestConfig,
    options?: RequestOptions
  ): Promise<T> {
    return this.request({ ...config, method: 'DELETE' }, options)
  }

  patch<T = any>(
    config: AxiosRequestConfig,
    options?: RequestOptions
  ): Promise<T> {
    return this.request({ ...config, method: 'PATCH' }, options)
  }

  // 请求
  async request<T = any>(
    config: AxiosRequestConfigRetry,
    options?: RequestOptions
  ): Promise<T> {
    // 放在最上面初始化会报错Cannot access 'useSettingStore' before initialization
    const settingStore = useSettingStore()
    const urlPrefix = this.options.requestOptions?.urlPrefix
    const url = urlPrefix
      ? window.location.origin + urlPrefix + (config.url ?? '')
      : window.location.origin + (config.url ?? '')
    // 组装所需接口数据
    settingStore.addRequestList({
      uuid: uuid(8, 16),
      url,
      type: config.method,
      headers: this.options.headers,
      body: config.data ? { ...toRaw(config.data) } : {},
      params: getUrlParams(url),
      label:
        (config.url ?? '').indexOf('?') !== -1
          ? (config.url ?? '').split('?')[0]
          : (config.url ?? '')
    })
    // 处理掉参数中出现undefined的选项
    // 优先 structuredClone（保留 Date/Map/Set）；但页面传下来的常是 Vue 响应式 Proxy，
    // structuredClone 对 Proxy 直接抛 DataCloneError（列表页因此整页发不出请求），
    // 因此必须回退到 JSON 拷贝，不能只判 typeof。
    config.params = config.params ? cloneParams(config.params) : config.params
    let conf: CreateAxiosOptions = cloneDeep(config)
    const transform = this.getTransform()

    const { requestOptions } = this.options

    const opt: RequestOptions = { ...requestOptions, ...options }

    const { beforeRequestHook, requestCatchHook, transformRequestHook } =
      transform || {}
    if (beforeRequestHook && isFunction(beforeRequestHook)) {
      conf = beforeRequestHook(conf, opt)
    }
    conf.requestOptions = opt

    conf = this.supportFormData(conf)
    return new Promise((resolve, reject) => {
      this.instance
        .request<any, AxiosResponse<Result>>(!config.retryCount ? conf : config)
        .then((res: AxiosResponse<Result>) => {
          if (transformRequestHook && isFunction(transformRequestHook)) {
            // 将对应接口的返回信息拼装到接口队列中
            settingStore.requestList.forEach((item, index) => {
              if (
                item.type.toLowerCase() === res.config.method &&
                res.request.responseURL.includes(item.url)
              ) {
                settingStore.addRequestListRes(index, res.data)
              }
            })
            try {
              const { data, status }: any = res
              if (status === 401) {
                // 修改点：原实现未处理 401，token 失效后仅弹 toast、页面卡死且每个接口弹一次。
                // 现清理本地登录态并跳转登录页；用模块级标志对并发 401 去重，只弹一次提示。
                localStorage.removeItem(TOKEN_NAME)
                if (!redirectingToLogin) {
                  redirectingToLogin = true
                  MessagePlugin.error('登录已失效，请重新登录')
                  router.push('/login')
                  setTimeout(() => {
                    redirectingToLogin = false
                  }, 1500)
                }
                // 401 视为鉴权失败，reject 而非 resolve，避免业务回调拿到错误响应继续运行
                reject(new Error(data?.msg || '未授权'))
                return
              }
              if (status === 403) {
                localStorage.removeItem(TOKEN_NAME)
                const confirmDialog = DialogPlugin.confirm({
                  header: '账号异常提示',
                  body: '账号在其他设备登录，请重新登录',
                  cancelBtn: null,
                  closeBtn: false, // 是否显示取消按钮
                  closeOnOverlayClick: false, // 是否可通过点击遮罩层关闭
                  closeOnEscKeydown: false, // 是否可通过按下 ESC 键关闭
                  confirmBtn: {
                    content: '返回登录页',
                    theme: 'primary',
                    loading: false
                  },
                  theme: 'warning',
                  onConfirm: () => {
                    router.push('/login')
                    // confirmDialog.update({
                    //   confirmBtn: { content: '提交中', loading: true }
                    // })
                    // // confirmDialog.update({ confirmLoading: true });
                    // // confirmDialog.setConfirmLoading(true);
                    const timer = setTimeout(() => {
                      // confirmDialog.update({ confirmLoading: false });
                      // confirmDialog.setConfirmLoading(false);
                      confirmDialog.hide()
                      clearTimeout(timer)
                    }, 50)
                  }
                })
              }
              if (data.code && data.code !== 200) {
                MessagePlugin.error(data.msg)
              }
              // 修改点：原代码仅做 requestList 拼装后直接 resolve(data)，transformRequestHook 从未被调用（死代码），
              // 业务错误（非 200/500）被当成功 resolve、调用方须自查 code。
              // 现真正调用 transformRequestHook：200/500 返回 data（行为不变），非 200/500 抛错转 reject（错误不再当成功）；
              // 204/put/patch/isReturnNativeResponse 场景返回 res，此处兼容回退为 data，保持既有调用方语义。
              try {
                const hookResult = transformRequestHook(res, opt)
                resolve(hookResult === res ? data : hookResult)
              } catch (err) {
                reject(err || new Error('请求错误!'))
              }
            } catch (err) {
              reject(err || new Error('请求错误!'))
            }
            return
          }

          resolve(res as unknown as Promise<T>)
        })
        .catch((e: Error | AxiosError) => {
          if (requestCatchHook && isFunction(requestCatchHook)) {
            reject(requestCatchHook(e, opt))
            return
          }
          if (axios.isAxiosError(e)) {
            // 在这里重写Axios的错误信息
          }
          reject(e)
        })
    })
  }
}
