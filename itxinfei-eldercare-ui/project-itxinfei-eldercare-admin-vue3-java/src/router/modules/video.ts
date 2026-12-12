import Layout from '@/layouts/index.vue'
import VideoIcon from '@/assets/test-img/icon_menu_cheliang.svg'

export default [
  {
    path: '/video',
    component: Layout,
    redirect: '/video/device',
    name: 'video',
    meta: { title: '视频监控', icon: VideoIcon },
    children: [
      {
        path: 'device',
        name: 'VideoDevice',
        component: () => import('@/pages/video/index.vue'),
        meta: { title: '设备管理' }
      }
    ]
  }
]
