<p align="center"><img src="docs/brand/banner.png" alt="心飞养老 · ITXINFEI ELDERCARE" width="100%"/></p>

<h1 align="center">心飞养老</h1>

<p align="center">
  <b>从长者入住到退住的完整智慧养老管理系统：院方用后台，家属用小程序，照护人员用移动端</b><br/>
  后端 Spring Boot 4.0.10 / JDK 25，管理后台 Vue 3 + TDesign，家属端与照护端为 UniApp；自有代码以 AGPL-3.0 双许可发布
</p>

<p align="center">
  <b>GitHub Pages</b>　
  <a href="https://itxinfei.github.io/itxinfei-eldercare/"><b>🌐 官网</b></a> ·
  <a href="https://itxinfei.github.io/itxinfei-eldercare/demo/admin/"><b>🖥 后台演示</b></a> ·
  <a href="https://itxinfei.github.io/itxinfei-eldercare/demo/family/"><b>👨‍👩‍👧 家属端</b></a> ·
  <a href="https://itxinfei.github.io/itxinfei-eldercare/demo/staff/"><b>🩺 照护端</b></a>
</p>

<p align="center">
  <b>Cloudflare</b>　
  <a href="https://itxinfei-eldercare.pages.dev/"><b>🌐 官网</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/admin/"><b>🖥 后台演示</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/family/"><b>👨‍👩‍👧 家属端</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/staff/"><b>🩺 照护端</b></a>
</p>

<p align="center">
  <a href="https://gitee.com/itxinfei/itxinfei-eldercare" target="_blank">Gitee</a> ·
  <a href="https://github.com/itxinfei/itxinfei-eldercare" target="_blank">GitHub</a> ·
  <a href="https://gitee.com/itxinfei/itxinfei-eldercare/releases">版本发布</a>
</p>

<p align="center">
  <a href="https://gitee.com/itxinfei/itxinfei-eldercare/stargazers"><img src="https://gitee.com/itxinfei/itxinfei-eldercare/badge/star.svg?theme=gvp" alt="star"></a>
  <a href="https://gitee.com/itxinfei/itxinfei-eldercare/members"><img src="https://gitee.com/itxinfei/itxinfei-eldercare/badge/fork.svg?theme=gvp" alt="fork"></a>
</p>

<p align="center">
  <img src="docs/badges/jdk.svg" alt="Java 25"/>
  <img src="docs/badges/spring-boot.svg" alt="Spring Boot 4.0.10"/>
  <img src="https://img.shields.io/badge/license-AGPL--3.0-blue.svg" alt="License AGPL-3.0"/>
</p>

<p align="center"><b>简体中文</b> · <a href="README.en.md">English</a></p>

<p align="center"><sub>演示站为静态 mock 数据，不对接真实后端；入口访问码 <code>itxinfei</code>（Cloudflare 与 GitHub Pages 一致），演示账号 <code>admin / 123456</code> 已预填。完整后端需按「快速开始」本地部署（后端端口 9995）；家属端与照护端为 UniApp 小程序/H5。GitHub Pages 为备用镜像。</sub></p>

<p align="center">
  <a href="#一这是什么">这是什么</a> ·
  <a href="#二两端">两端</a> ·
  <a href="#三技术栈">技术栈</a> ·
  <a href="#五快速开始">快速开始</a> ·
  <a href="#七安全">安全</a> ·
  <a href="https://gitee.com/itxinfei/itxinfei-eldercare/releases">版本发布</a>
</p>

---

> 这是软件项目，不是某家真实养老院的介绍。仓库内的机构信息、长者档案、费用数据全部为演示数据，机构名称与规模描述不指向任何真实主体。

## 一、这是什么

从长者入住到退住的完整业务系统：管理后台给院方员工用，家属端在小程序里看老人、缴费、下单服务。

两端共用一套接口，权限模型不同：后台能改数据，家属端只能看自己的。

## 60 秒看懂：痛点 → 系统怎么解

| 你关心的 | 心飞养老怎么解 |
| --- | --- |
| 入住、护理、费用、健康数据分散，院方重复录入 | 一套后台串起来访、入退住、护理、账单与数据看板 |
| 家属问老人情况要打电话找护士 | 家属端小程序自助查档案、账单、下单服务、请假 |
| 请假/外出/退住审批流程常变 | 用 Flowable 工作流引擎，改配置不改代码 |
| 老人健康异常发现不及时 | 对接阿里云 IoT，健康数据记录 + 异常提醒 |
| 后台与家属端权限混在一起有风险 | 两端共用接口但权限模型分离，家属端只见自己的数据 |

## 二、两端
<p align="center">
  <img src="docs/images/心飞-架构图@2x.png" alt="心飞养老功能架构" width="820">
</p>

上面是功能全景：左侧家属端（小程序），中间管理后台（来访、入退住、护理、财务、权限、智能监测），右侧是对接的第三方系统（微信支付、文件存储、工作流引擎、阿里云 IoT 等）。

### 1、管理后台（Vue 3 + TDesign）

- 来访与接待、入住与退住、在住长者档案
- 护理服务记录、服务派单、排班
- 费用账单、押金、缴费记录
- 请假与外出审批（Flowable 工作流）
- 健康数据记录、异常提醒
- 房间与床位管理
- 数据看板

### 2、家属端（UniApp 小程序）

- 查看老人档案与在院情况
- 在线缴费、查看账单
- 服务下单、请假申请
- 与护理人员沟通

## 三、技术栈

| 层 | 选型 |
|---|---|
| 后端 | Spring Boot 4.0.10、JDK 25、Spring Security |
| 持久 | MyBatis-Plus 3.5.18.1（Boot4 starter）、PageHelper 6.1.1、Druid 1.2.28 |
| 缓存 | Redis 8.10.3、Redisson 4.8.0 |
| 工作流 | Flowable 7.2.0 |
| 调度 | XXL-JOB 3.5.0 |
| 云 | 阿里云 OSS 3.17.4、阿里云 IoT（AMQP，对接硬件） |
| 支付 | 微信支付 0.4.7 |
| 文档 | springdoc-openapi 3.1.1（Swagger UI） |
| 前端 | Vue 3 + TypeScript + Vite + TDesign；小程序用 UniApp |

工作流引擎选 Flowable 而不是自己写状态机，是因为请假、外出、退住这些流程会改——院方换个审批层级，改配置比改代码便宜。

## 关键数字

以下数字来自本 README 技术栈表与功能描述，可核对（结构/版本统计，非压测数据）：

- **2** 端：院方管理后台（Vue 3 + TDesign）+ 家属端小程序（UniApp）
- 核心能力 **6** 类：来访接待、入退住、护理派单、费用账单、审批流、健康监测
- 后端基线 **Spring Boot 4.0.10 / JDK 25**，集成 **10+** 个组件（Redis、Flowable、XXL-JOB、阿里云 OSS/IoT、微信支付等）

## 四、环境要求

| 项 | 要求 | 说明 |
|---|---|---|
| JDK | 25 | 字节码目标 25，`<release>25</release>` 已配置，构建机必须是 JDK 25 |
| Maven | 3.6+ | 需能访问 Flowable 专用仓库 |
| MySQL | 8.4.13 | 脚本用 `utf8mb4_0900_ai_ci` 排序规则，5.7 导入直接报错 |
| Redis | 8.10.3 | — |
| Node | 24.16.0 | 前端构建（全仓统一 24.16.0，见 `.nvmrc`） |

MySQL 版本这条不是建议，是硬门槛。用 5.7 建库会在导入 SQL 时失败，报的错还跟字符集无关，容易查半天。

## 五、快速开始

前后端同仓：后端 Maven 多模块，前端在 `itxinfei-eldercare-ui/`。

1. 拉代码，复制配置模板
2. 填配置，打包
3. 起后端，再起前端

```bash
git clone https://gitee.com/itxinfei/itxinfei-eldercare.git
cd itxinfei-eldercare

# 配置文件不入库，只有脱敏模板
cp itxinfei-eldercare-web/src/main/resources/application-example.yml \
   itxinfei-eldercare-web/src/main/resources/application.yml

mvn clean package -DskipTests
java -jar itxinfei-eldercare-web/target/itxinfei-eldercare-web.jar
```

`application.yml` 里要填：数据源、Redis、JWT 密钥（`itxinfei-eldercare.framework.jwt.base64-encoded-secret-key`）、阿里云 OSS 与 IoT、微信小程序 appId/appSecret。能走环境变量就别写明文。

后端端口 `9995`，接口文档 `http://localhost:9995/swagger-ui/index.html`。

前端：

```bash
cd itxinfei-eldercare-ui/project-itxinfei-eldercare-admin-vue3-java
npm install
npm run dev
```

家属端小程序在 `itxinfei-eldercare-ui/project-itxinfei-eldercare-xcx-uniapp-java/`，用 HBuilderX 打开，「发行 → 微信小程序」，产物在 `mp-weixin`。

生产部署（MySQL 建库、Redis、xxl-job-admin、Docker 编排、Nginx、小程序发布）见仓库根的[部署文档.md](./部署文档.md)。库名 `itxinfei-eldercare-auth` 带连字符，建库语句里记得加反引号。

## 六、工程结构

```
itxinfei-eldercare/
├── itxinfei-eldercare-common      统一响应、基类、异常体系、工具类
├── itxinfei-eldercare-framework   配置、拦截器、OSS / Swagger / MyBatis 集成
├── itxinfei-eldercare-security    权限认证、JWT
├── itxinfei-eldercare-pay         微信扫码支付
├── itxinfei-eldercare-service     业务逻辑与 MyBatis 映射
├── itxinfei-eldercare-web         RESTful 接口与启动入口
└── itxinfei-eldercare-ui          管理后台（Vue3）+ 家属端（UniApp）
```

## 七、安全

- **真实密钥不入库** —— `application.yml` 在 `.gitignore` 里，仓库只有 `application-example.yml`
- **克隆后自行建配置** —— 填自己的密钥，不要复用任何示例值
- **不要把含真实密钥的配置贴到 Issue 或 PR**
- **若密钥曾误入仓库** —— 去阿里云 RAM、微信公众平台轮换，并清理 Git 历史

## 界面截图

> 以下为仓库自带在线演示站（`docs/demo/`，静态演示数据，不对接真实后端）的真实运行截图，2026-12-15 用 Chrome 实拍，未做修饰。

<div align="center">
<img src="docs/screenshots/demo-admin-01.png" alt="管理后台 · 工作台" width="100%">
</div>

<p align="center"><sub>管理后台 · 工作台</sub></p>

<div align="center">
<img src="docs/screenshots/demo-admin-02.png" alt="管理后台 · 老人档案" width="100%">
</div>

<p align="center"><sub>管理后台 · 老人档案</sub></p>

<div align="center">
<img src="docs/screenshots/demo-admin-03.png" alt="管理后台 · 护理计划" width="100%">
</div>

<p align="center"><sub>管理后台 · 护理计划</sub></p>

<div align="center">
<img src="docs/screenshots/demo-admin-04.png" alt="管理后台 · 告警中心" width="100%">
</div>

<p align="center"><sub>管理后台 · 告警中心</sub></p>

## 边界与限制

- 在线演示为 mock 数据，不请求真实后端；阿里云 IoT、微信支付、文件存储等需真实账号与密钥，仓库不含凭据。
- 未附压测报告与性能数字；上文数字是结构与版本统计，不是性能数据。
- 界面截图当前以功能架构图为主，未收录真实系统 UI 截图，不把架构图当作界面截图。
- 项目用于学习与二次开发参考，生产部署前需自行完成安全审计与合规评估。

## 八、开源协议

本项目采用**双许可**：默认 [AGPL-3.0](./LICENSE)，是 OSI 认证的开源协议。可免费使用、修改、分发，包括商业用途；通过网络向用户提供服务时，须按协议第 13 条公开修改后的完整源码。闭源商用需购买商业许可，见 [LICENSE-COMMERCIAL.md](./LICENSE-COMMERCIAL.md)。

| 用途 | 许可选择 |
|---|---|
| 个人学习、研究、教学、毕业设计 | AGPL-3.0，免费 |
| 自有的开发、测试、演示环境 | AGPL-3.0，免费 |
| 生产环境部署、商业运营 | AGPL-3.0（公开修改后的源码）或商业许可（闭源） |
| 对外提供服务（SaaS、私有化交付、二次开发转售、接单收费） | AGPL-3.0（公开修改后的源码）或商业许可（闭源） |

## 九、交流

作者：心飞为你飞（itxinfei）

<p align="center">
  <a href="https://qm.qq.com/cgi-bin/qm/qr?k=0&group_code=661543188"><img src="https://img.shields.io/badge/QQ%E7%BE%A4-661543188-blue.svg?logo=tencentqq&logoColor=white" alt="QQ群"></a>
  <a href="mailto:itxinfei@gmail.com"><img src="https://img.shields.io/badge/email-itxinfei%40gmail.com-orange.svg" alt="email"></a>
</p>

## 联系

技术问题、bug 反馈、合作与闭源商用授权，都可以直接找我：

- 邮箱：[itxinfei@gmail.com](mailto:itxinfei@gmail.com)
- QQ：747011882 · QQ 群：[661543188](https://qm.qq.com/cgi-bin/qm/qr?k=gNgch-wCkfUu-QbI7DZSudrax2BN7vY0)
- 微信公众号：心飞为你飞 · 扫码关注
  <img src="wechat-qr.jpg" alt="心飞为你飞 公众号二维码" width="160">
- Gitee：[gitee.com/itxinfei](https://gitee.com/itxinfei) · GitHub：[github.com/itxinfei](https://github.com/itxinfei)

## 商业交付方案

本仓源码以 Apache-2.0 协议开源，可自由修改与商用，不收授权费。若需要在此基础上部署上线、按你的业务改造，或由我方承担交付，请先看方案：

- [在线查看方案](docs/paid/商业交付方案-eldercare.md)　|　[下载 Word 版](docs/paid/商业交付方案-eldercare.docx)
- 咨询与报价：itxinfei@gmail.com
