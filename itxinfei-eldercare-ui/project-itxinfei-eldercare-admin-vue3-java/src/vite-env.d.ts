/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_APP_SOCKET_URL: string
  readonly VITE_APP_API_BASE_URL: string
  readonly VITE_APP_WS_BASE_URL: string
  // 任何以 VITE_ 开头的环境变量
  readonly [key: string]: string | undefined
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
