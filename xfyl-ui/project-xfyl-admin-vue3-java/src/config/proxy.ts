export default {
  isRequestProxy: true,
  development: {
    // 开发环境接口请求
    host: 'http://localhost:9995',
    // 开发环境 cdn 路径
    cdn: ''
  },
  test: {
    // 测试环境接口地址
    host: 'http://localhost:9995',
    // 测试环境 cdn 路径
    cdn: ''
  },
  release: {
    // 正式环境接口地址：留空 = 请求走相对路径 /api/**，由部署侧 nginx 反代到后端（见 部署文档.md 5.2）。
    // 修改点：原写死 http://localhost:9995 会被打进生产包，任何非本机访问都指向访客自己的 localhost，全站接口必挂。
    // 需要直连后端（无同域反代）时，把此处改为 http://<后端主机>:9995 即可。
    host: '',
    // 正式环境 cdn 路径
    cdn: ''
  }
}
