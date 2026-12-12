import { createApp } from 'vue'
import App from './App.vue'
import store from './store'
// 修改点：恢复页面级鉴权拦截器注册（原被注释为死代码，页面跳转不校验登录态）。
// 该拦截器内置白名单（登录/首页/我的），未登录访问受保护页面会跳转登录页。
import '@/utils/interceptor.js'
import NavBar from '@/components/Navbar/index.vue'
import NetFail from '@/components/NetFail/index.vue'
	// 底部导航
	import UniFooter from '@/components/Foot/index.vue';
// import Vue from 'vue'

const app = createApp(App)
app.use(store)
app.mount('#app')

app.component('nav-bar', NavBar);
app.component('uni-footer', UniFooter);
app.component('net-fail', NetFail);