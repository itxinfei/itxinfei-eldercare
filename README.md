<p align="center"><img src="docs/brand/banner.png" alt="心飞养老 · ITXINFEI ELDERCARE" width="100%"/></p>

<h1 align="center">心飞养老 · 智慧养老管理系统</h1>

<p align="center">
  <b>长者入住到退住全流程 · 院方后台 · 家属小程序 · 照护移动端</b><br/>
  6 个 Maven 模块、787 个 Java 文件、84 个 Controller、管理后台 287 个 Vue 页面；Spring Boot 4.0.10 + JDK 25 + Flowable 7.2.0
</p>

<p align="center">
  <b>GitHub Pages</b>　
  <a href="https://itxinfei-eldercare.pages.dev/"><b>🌐 官网</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/admin/"><b>🖥 院方后台演示</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/family/"><b>👨‍👩‍👧 家属端演示</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/staff/"><b>🩺 照护端演示</b></a>
</p>

<p align="center">
  <b>Cloudflare</b>　
  <a href="https://itxinfei-eldercare.pages.dev/"><b>🌐 官网</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/admin/"><b>🖥 院方后台演示</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/family/"><b>👨‍👩‍👧 家属端演示</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/staff/"><b>🩺 照护端演示</b></a>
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

<p align="center"><sub>演示站为静态 mock 数据，不对接真实后端；入口访问码 <code>itxinfei</code>（Cloudflare 与 GitHub Pages 一致），演示账号 <code>admin / 123456</code> 已预填。完整后端按「启动」与 <a href="部署文档.md">部署文档.md</a> 本地部署（后端端口 9995）；家属端 / 照护端为 UniApp 工程，可构建 H5 与微信小程序。GitHub Pages 为备用镜像。</sub></p>

---

> **⚠️ 先说清楚：克隆下来跑不起来是正常的**
>
> 本仓库只开放源码，不含建库脚本。数据库表结构与初始化数据随商业授权 / 私有化部署交付，克隆后启动连不上数据源属于预期现象，不是文件漏传。
>
> - **只想知道长什么样** → 点上面的演示地址，静态 mock 数据，不用装任何东西。
> - **要能真跑起来** → 拿预置虚拟机镜像（数据库、缓存、注册中心、消息队列全部配好，导入即用），或走私有化交付同时获取建库脚本。
> - **只想读代码、看架构** → 完全不受影响。
>
> 联系方式见文末。

## 60 秒看懂

心飞养老是一套覆盖**长者入住、评估、照护、费用到退住**全流程的智慧养老管理系统：院方使用 Vue 3 + TDesign 管理后台，家属通过 UniApp 小程序 / H5 查看老人、缴费与下单服务，照护人员使用移动端处理护理任务。后端为 Spring Boot 单体应用（6 个 Maven 模块、1 个启动类，端口 9995），持久层 MyBatis-Plus + Druid + MySQL，Redis / Redisson 缓存，集成 Flowable 工作流、XXL-Job 定时任务与 springdoc 接口文档，并含独立的 security 与 pay 模块。在线演示提供 admin / family / staff 三个静态端。

| 你关心的事 | 心飞养老怎么解 |
| --- | --- |
| 长者入住到退住流程长、单据多 | 入住、评估、照护计划、护理记录、费用与退住等业务模块由 service / web 分层承载 |
| 院方审批与流程流转 | 集成 Flowable 7.2.0 工作流引擎，支撑审批与业务流程（含 flowable 补丁 SQL） |
| 家属想随时看老人、缴费、约服务 | UniApp 家属端工程（H5 / 微信小程序），`docs/demo/family` 提供静态演示 |
| 照护人员移动作业 | 照护端静态演示 `docs/demo/staff`，移动任务与护理记录 |
| 定时任务与调度 | XXL-Job 分布式调度（`xxl-job-core`，含初始化脚本） |
| 想先看界面又不想起后端 | `docs/demo/` 三端静态 mock（admin / family / staff），访问码 `itxinfei` |

> 这是**养老行业学习与二次开发工程**，不是某家真实养老院的生产系统；仓库内机构、长者与费用数据均为演示 / 结构数据，在线演示为静态 mock，见文末[边界](#边界)。

---

## 三条主线

```text
长者生命周期主线  入住登记 → 评估 → 照护计划 → 护理/服务记录 → 费用结算 → 退住
院方运营管理主线  admin 后台(Vue3+TDesign,dev 3001) · Flowable 审批 · XXL-Job 调度 · security 鉴权
家属照护协同主线  UniApp 家属端(H5/mp-weixin) · 缴费/服务/通知；docs/demo 另含 staff 照护端演示
技术底座主线      Spring Boot 单体(EldercareApplication,9995) · MyBatis-Plus · Druid · MySQL · Redis/Redisson
```

以上为模块职责与业务主线梳理；Flowable 流程定义、XXL-Job 执行器注册、支付与家属端接口的运行时行为需在完整中间件环境验证，见[边界](#边界)。

---

## 关键数字

| 指标 | 结果 | 口径 |
| --- | --- | --- |
| 根 Maven 模块 | **6 个** | common / framework / pay / security / service / web（根 `pom.xml` 实测，2026-12-19） |
| 启动类 | **1 个** | `itxinfei-eldercare-web` 的 `EldercareApplication`（单体，无 Spring Cloud） |
| Java 源文件 | **787 个** | 不含 `target/`，2026-12-19 实测 |
| Controller / Mapper | **84 个 / 101 个** | `*Controller.java`、`*Mapper.java` 实测 |
| 管理后台页面 | **287 个 `.vue`** | `itxinfei-eldercare-admin`（admin-vue3-java 工程 `src` 实测） |
| UniApp 页面 | **22 个 `.vue`** | `itxinfei-eldercare-app` 的 `pages/` 目录（另含根 `App.vue`；`uni_modules/` 第三方组件不计） |
| 在线演示端 | **3 个 + assets** | admin / family / staff（`docs/demo/`，均有 `index.html`） |
| 主数据库脚本 | **69 张表（纯 DDL，0 条 INSERT）** | 根目录 [`itxinfei-eldercare.sql`](itxinfei-eldercare.sql)；种子 / 补丁另见 `_seed_o.sql`、`flowable_fix*.sql`、`init-xxl-job.sql` 等（反引号文件名，未做链接） |
| 技术基线 | **Boot 4.0.10 / JDK 25** | MyBatis-Plus 3.5.18.1 · Flowable 7.2.0 · Druid 1.2.28 · Vue 3.5.46 · TDesign 1.21.0 |
| 构建验证 | **compile 通过** | 2026-12-19 本机根工程 `mvn -DskipTests compile` EXIT=0 |

<sub>数字来自仓库源码、`pom.xml`、`package.json` 与 SQL 统计，是工程结构统计，不是性能压测数据；演示站只证明界面，不证明后端。</sub>

---

## 为什么选它

| 差异点 | 做到什么 |
| --- | --- |
| **养老全流程** | 入住、评估、照护、护理、费用、退住等业务域覆盖长者完整生命周期 |
| **三端协同** | 院方 TDesign 后台 + UniApp 家属端（H5 / 微信小程序）+ 照护端演示，角色清晰 |
| **工作流与调度** | Flowable 7.2.0 审批流程 + XXL-Job 定时任务，贴近院方实际运营 |
| **现代后台** | Vue 3.5 + Vite 8 + TypeScript + TDesign Vue Next 1.21 + Pinia + ECharts，含 mock 与持久化插件 |
| **可容器化部署** | 根 `docker-compose.yml` 编排 web 与 admin 两个应用服务，附后端 / 前端 Dockerfile 与中文[部署文档](部署文档.md) |
| **双许可模式** | 默认 AGPL-3.0 开源，另提供付费商业许可可闭源使用（见[授权与联系](#授权与联系)） |
| **演示开箱** | admin / family / staff 三端静态 mock，访问码 `itxinfei`，无需先起后端 |
| **工程资产完整** | DESIGN / CONTRIBUTING / SECURITY / CHANGELOG / CODE_OF_CONDUCT、英文 README、商业方案齐备 |

<details>
<summary>展开：后端模块职责</summary>

| 模块 | 职责（据模块名与依赖整理） |
| --- | --- |
| `itxinfei-eldercare-web` | 启动入口与 Web 层（`EldercareApplication`，端口 9995），聚合各模块 |
| `itxinfei-eldercare-service` | 养老核心业务服务（长者、照护、费用、入住退住等） |
| `itxinfei-eldercare-framework` | 核心框架：MyBatis-Plus、Druid、Redis / Redisson、Flowable、springdoc 等装配 |
| `itxinfei-eldercare-common` | 公共工具、通用模型与基础组件 |
| `itxinfei-eldercare-security` | 认证鉴权与安全相关能力（独立模块，具体框架以其 `pom.xml` / 配置为准） |
| `itxinfei-eldercare-pay` | 支付相关能力（独立模块，具体支付渠道与合规需在接入时审计） |

> 本仓为**单体应用**：6 个 Maven 模块由 web 统一启动，未使用 Spring Cloud / Nacos；Flowable、XXL-Job、Redis 等为外部中间件 / 引擎。

</details>

---

## 界面

> ⚠️ 以下为仓库自带静态演示站 `docs/demo/` 的 **mock 截图**（2026-12 整理），数据全为前端假数据，**不对接真实后端、非 192.168.20.88 运行环境**。

<table>
<tr>
<td align="center" width="50%">
  <img src="docs/screenshots/demo-admin-01.png" alt="院方后台 1" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>院方后台</b> · 工作台（mock）</sub>
</td>
<td align="center" width="50%">
  <img src="docs/screenshots/demo-admin-02.png" alt="院方后台 2" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>院方后台</b> · 长者 / 照护管理（mock）</sub>
</td>
</tr>
<tr>
<td align="center" width="50%">
  <img src="docs/screenshots/demo-admin-03.png" alt="院方后台 3" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>院方后台</b> · 费用 / 流程（mock）</sub>
</td>
<td align="center" width="50%">
  <img src="docs/screenshots/demo-admin-04.png" alt="院方后台 4" width="100%" style="border:1px solid #e5e7eb;border-radius:6px;"/>
  <br/><sub><b>院方后台</b> · 系统管理（mock）</sub>
</td>
</tr>
</table>

完整可点界面见[在线演示](https://itxinfei-eldercare.pages.dev/demo/)：`admin`（院方后台）、`family`（家属端）、`staff`（照护端），入口访问码 `itxinfei`，演示账号 `admin / 123456` 已预填。家属端与照护端当前在 `docs/demo/` 为静态演示，本轮未提供专属截图。

---

## 架构

```text
接入层   admin 后台(Vue3+TDesign,dev 3001) · UniApp 家属端(H5/mp-weixin) · docs/demo 静态端(family/staff)
应用层   itxinfei-eldercare-web(EldercareApplication,9995)
业务层   service(养老核心) · security(鉴权) · pay(支付) · framework(装配) · common(公共)
能力层   Flowable 7.2.0(工作流) · XXL-Job(调度) · Redisson/Redis(缓存) · springdoc(接口文档)
数据层   MySQL(MyBatis-Plus 3.5.18.1 + Druid 1.2.28) · 主脚本 69 表
部署层   docker-compose.yml(web + admin) · web/Dockerfile · admin/Dockerfile · 部署文档.md
```

本项目为**单体分层架构**：所有模块由 `itxinfei-eldercare-web` 统一聚合启动（端口 **9995**），不经过 Spring Cloud 网关与注册中心；管理后台 Vite 开发服务端口 **3001**，UniApp 端通过 H5 / 微信小程序构建运行。根 `docker-compose.yml` 仅编排 `itxinfei-eldercare-web` 与 `itxinfei-eldercare-admin` 两个应用服务，MySQL、Redis、XXL-Job 调度中心等中间件按[部署文档](部署文档.md)独立准备。

---

## 技术栈

| 层 | 选型（版本以 `pom.xml` / `package.json` 实测为准） |
| --- | --- |
| 基础框架 | JDK 25 · Spring Boot **4.0.10**（单体，**未使用 Spring Cloud**） |
| 持久层 | MyBatis-Plus **3.5.18.1**（`mybatis-plus-spring-boot4-starter`，兼容原生 XML Mapper）· Druid **1.2.28**（`druid-spring-boot-4-starter`）· MySQL（`com.mysql:mysql-connector-j`） |
| 缓存 / 锁 | Redis（`spring-boot-starter-data-redis`）· Redisson 4.x 适配层（版本由根 POM 管理） |
| 工作流 / 调度 | Flowable **7.2.0**（`flowable-spring-boot-starter`）· XXL-Job（`xxl-job-core`，调度中心需独立部署） |
| 接口文档 | springdoc-openapi（替代 knife4j，访问 `/swagger-ui/index.html`） |
| 安全 / 支付 | 独立 `itxinfei-eldercare-security` 与 `itxinfei-eldercare-pay` 模块（具体实现以源码为准，支付接入需单独合规审计） |
| 管理后台前端 | Vue 3.5.46 · Vite 8.4.1 · TypeScript 6.0.3 · **TDesign Vue Next 1.21.0** · Pinia 4.1.0（含持久化插件）· vue-router 5.6.0 · ECharts 5.5.1 · axios 1.7.9 · Less · mockjs / vite-plugin-mock |
| 家属 / 照护端 | UniApp + Vue 3（HBuilderX 工程，`dev:h5` / `build:h5` / `dev:mp-weixin` / `build:mp-weixin`），`pages/` 22 个 `.vue` |
| 前端工程 | `itxinfei-eldercare-admin`（`itxinfei-eldercare-ui/project-itxinfei-eldercare-admin-vue3-java`，dev **3001**，`npm run build` 含 `vue-tsc`）；`itxinfei-eldercare-app`（`project-itxinfei-eldercare-xcx-uniapp-java`）；根 `.nvmrc` 固化 Node 24.16.0（admin `engines` 要求 node>=24.16.0 / npm>=11） |
| 构建 / 部署 | Maven 多模块 · npm / Vite · Dockerfile ×2 · `docker-compose.yml` · 仅 `deploy-cf-pages.yml` 官网部署工作流 |

<sub>版本取自根 / 子模块 `pom.xml` 与两个前端工程 `package.json`（2026-12-19 实测）；Flowable、XXL-Job、Redisson 等版本由根 POM `dependencyManagement` 统一管理。</sub>

---

## 启动

**前置环境**：JDK 25、Maven 3.9+、Node 24.16.0（根 `.nvmrc`）、MySQL 8.x、Redis；使用工作流 / 定时任务时还需 Flowable 表与 XXL-Job 调度中心。

**第 1 步：准备数据库。** 按[部署文档](部署文档.md)创建数据库（文档示例库名 `itxinfei-eldercare-auth`，含连字符，建库语句需用反引号包裹；实际以 `application.yml` 数据源配置为准），导入根目录 [`itxinfei-eldercare.sql`](itxinfei-eldercare.sql)。⚠️ 该主脚本实测为 **69 张表结构、0 条 INSERT**，种子数据与 Flowable / XXL-Job 初始化需参考仓库内 `_seed_o.sql`、`flowable_fix2/3/4.sql`、`init-xxl-job.sql` 等脚本及[部署文档](部署文档.md)，不要假设主 SQL 可直接得到完整演示数据。

**第 2 步：配置后端。** 编辑 `itxinfei-eldercare-web/src/main/resources/application.yml`（另有 `application-example.yml` 模板），修改 MySQL 数据源、Redis 地址 / 口令、XXL-Job 调度中心地址与 Flowable 相关配置；后端服务端口 **9995**（Redis 6379 为中间件端口，勿混淆）。

**第 3 步：构建并启动后端。**

```bash
mvn clean install
# 或仅启动 web 模块：mvn -pl itxinfei-eldercare-web -am spring-boot:run
```

启动 `itxinfei-eldercare-web` 的 `EldercareApplication`，服务端口 **9995**。2026-12-19 本机根工程 `mvn -DskipTests compile` **EXIT=0**。

**第 4 步：启动管理后台。**

```bash
cd itxinfei-eldercare-ui/project-itxinfei-eldercare-admin-vue3-java
npm install
npm run dev        # Vite 开发服务，端口 3001
npm run build      # 生产构建（vue-tsc --noEmit && vite build）
```

**第 5 步：启动家属 / 照护 UniApp 端。** 该工程为 HBuilderX + uni-app Vue3 结构（含 `pages.json` / `manifest.json`）：可用 HBuilderX 打开运行到 H5 / 微信小程序，或在工程目录执行 `npm run dev:h5`、`npm run dev:mp-weixin`；微信小程序最终需用微信开发者工具上传，不走 Docker。

**第 6 步：访问与演示。** 后端与 admin 启动后按 Vite 代理联调；只想看界面可直接访问[在线演示](https://itxinfei-eldercare.pages.dev/demo/)，入口访问码 `itxinfei`，`admin / 123456` 已预填，静态演示不校验密码。

**配置替换提醒：** 数据库 / Redis / XXL-Job 口令、JWT 或安全密钥、支付与第三方接口凭据均为开发默认或需自行申请，部署必须替换；不要把真实长者信息、支付密钥与生产数据提交进仓库。

---

## 文档与资源

| 内容 | 位置 |
| --- | --- |
| 在线演示（admin / family / staff） | [`docs/demo/`](docs/demo/) |
| 界面截图（4 张，均为后台） | [`docs/screenshots/`](docs/screenshots/) |
| 本地徽章 | [`docs/badges/`](docs/badges/)（`jdk.svg`、`spring-boot.svg`） |
| Docker 部署文档（中文） | [`部署文档.md`](部署文档.md) |
| 主数据库结构脚本（69 表） | [`itxinfei-eldercare.sql`](itxinfei-eldercare.sql) |
| 容器编排 | [`docker-compose.yml`](docker-compose.yml)（web + admin） |
| 后端 / 前端镜像 | [`itxinfei-eldercare-web/Dockerfile`](itxinfei-eldercare-web/Dockerfile) · [`admin Dockerfile`](itxinfei-eldercare-ui/project-itxinfei-eldercare-admin-vue3-java/Dockerfile) |
| 管理后台前端 | [`itxinfei-eldercare-ui/project-itxinfei-eldercare-admin-vue3-java/`](itxinfei-eldercare-ui/project-itxinfei-eldercare-admin-vue3-java/) |
| UniApp 家属端 | [`itxinfei-eldercare-ui/project-itxinfei-eldercare-xcx-uniapp-java/`](itxinfei-eldercare-ui/project-itxinfei-eldercare-xcx-uniapp-java/) |
| 商业交付方案 | [在线查看方案](docs/paid/商业交付方案-eldercare.md) · [Word 版](docs/paid/商业交付方案-eldercare.docx) |
| 开源 / 商业许可 | [`LICENSE`](LICENSE)（AGPL-3.0）· [`LICENSE-COMMERCIAL.md`](LICENSE-COMMERCIAL.md) |
| 贡献 / 安全 / 变更 / 设计 | [`CONTRIBUTING.md`](CONTRIBUTING.md) · [`SECURITY.md`](SECURITY.md) · [`CHANGELOG.md`](CHANGELOG.md) · [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md) · [`DESIGN.md`](DESIGN.md) |
| 公众号二维码 | [`wechat-qr.jpg`](wechat-qr.jpg) |
| 官网部署工作流 | [`.github/workflows/deploy-cf-pages.yml`](.github/workflows/deploy-cf-pages.yml) |
| 英文 README | [`README.en.md`](README.en.md) |

> 仓库根目录还存在若干历史过程文件（如 `cc*.log`、`pkg*.log`、`_ddl.sql`、`_q.sql`、`.db_tables*.txt`、`xfyl-sql.zip`、`_bak/`、各类 AI 工具配置目录等），它们不是正式交付资产，本 README 不逐一引用；以本表列出的源码、SQL、部署文档与 `docs/` 为准。

---

- [接口文档生成规范.md](docs/接口文档生成规范.md)

## 上游来源与归属

本项目并非从零原创，包含源自以下公开项目的代码或设计元素（上游名称依据本地提交记录、包结构与代码特征核对）：

- **中州养老**：整套系统二次开发。该部分原始著作权归原作者所有，许可以其上游发布时附带的许可证为准（原始许可尚待核实，需人工确认后方可再许可）。

本仓 LICENSE 仅覆盖我方改写与新增的部分，不构成对上游代码的再许可。如需将上游部分用于闭源商用，请自行联系原作者取得授权；来源说明另见根目录 NOTICE。

## 边界

诚实说清楚，免得你踩坑：

- **学习 / 二次开发工程，非开箱即用的生产养老系统**：`docs/demo/` 三端为静态 mock，不连后端，不能验证真实入住、照护、费用、支付与审批流程；未做生产级压测与安全审计。
- **AGPL-3.0 强 Copyleft + 商业双许可**：默认以 AGPL-3.0 开源，通过网络向用户提供服务时须按 AGPL 第 13 条提供修改后的完整源码，衍生作品继续以 AGPL 授权；若需闭源商用 / 豁免开源义务，须购买商业许可，详见 [`LICENSE-COMMERCIAL.md`](LICENSE-COMMERCIAL.md)。这与多数心飞业务仓的 Apache-2.0 不同，商用前务必确认许可。
- **主 SQL 为纯结构脚本**：`itxinfei-eldercare.sql` 实测 69 张表、0 条 INSERT，完整初始化需结合 `_seed_o.sql`、`flowable_fix*.sql`、`init-xxl-job.sql` 与[部署文档](部署文档.md)；Flowable 与 XXL-Job 还需各自的引擎 / 调度中心表。
- **单体架构，不是微服务**：只有 1 个启动类、未使用 Spring Cloud / Nacos；6 个 Maven 模块是代码分层，不是独立部署服务。
- **中间件与部署口径**：根 `docker-compose.yml` 仅含 web 与 admin 两个应用服务，MySQL / Redis / XXL-Job 调度中心需独立准备；[部署文档](部署文档.md)中的示例 IP（`172.168.20.222`）、MySQL 8.0 / Redis 6.x / xxl-job-admin 2.3.0 等为该文档编写时的历史示例，生产部署以实际环境与全局部署手册为准，不要直接照搬 IP 与版本。
- **UniApp 端形态**：家属端为 HBuilderX + uni-app Vue3 工程，`package.json` 仅提供 `dev:h5` / `build:h5` / `dev:mp-weixin` / `build:mp-weixin` 脚本，微信小程序需用微信开发者工具上传；`docs/demo/staff` 照护端是静态演示，不等于独立的可构建 UniApp 工程。
- **安全与支付需自行加固 / 审计**：`security` 与 `pay` 模块的具体鉴权框架、支付渠道与合规实现以源码为准；生产必须替换默认口令、JWT / 安全密钥与支付凭据，并完成越权、SQL 注入、支付回调与个人信息保护（长者 / 家属敏感数据）审计。
- **截图与演示口径**：`docs/screenshots/` 为 2026-12 静态演示整理，`docs/demo/` 为 mock 数据，均非 192.168.20.88 运行环境；本轮未对真实运行环境截图。

---

## 开源版与商业交付

本项目采用**双许可（dual licensing）**：默认以 **AGPL-3.0** 开源（见 [`LICENSE`](LICENSE)），可自由使用、修改与分发（含商业用途），但通过网络提供服务时须遵守 AGPL 第 13 条的源码开放义务，衍生作品继续以 AGPL 授权；购买**商业许可**后可闭源使用并豁免 AGPL 开源义务，详见 [`LICENSE-COMMERCIAL.md`](LICENSE-COMMERCIAL.md)。商业方案见：[在线查看方案](docs/paid/商业交付方案-eldercare.md)　|　[下载 Word 版](docs/paid/商业交付方案-eldercare.docx)。

| 项目 | AGPL 开源版（本仓库） | 商业许可 / 交付 |
| --- | --- | --- |
| 养老核心 | 入住 / 照护 / 费用 / 退住等模块源码 | 闭源商业授权、业务流程定制与行业化改造 |
| 三端 | 院方后台 + UniApp 家属端 + 静态照护演示 | 照护端 / 小程序 / APP 定制与多端联调 |
| 流程与调度 | Flowable 工作流、XXL-Job 集成骨架 | 审批流、调度任务与报表定制 |
| 部署 | 源码 + compose + Dockerfile + 部署文档 | MySQL / Redis / XXL-Job 生产部署、Nginx 与备份 |
| 运维合规 | 自行维护 | 压测、安全加固、个人信息保护、支付对接与按年维护 |

常见合作方式：养老机构私有化部署、家属 / 照护多端开发、Flowable 审批与费用流程定制、支付与硬件（呼叫 / 门禁 / 健康设备）对接、按年维护。报价按机构规模、模块范围、端数量与集成深度算，不按仓库算；咨询写明「eldercare 商业咨询」，说清床位 / 长者规模、是否需要小程序 / 照护端 / 支付与现有系统集成，我按此出方案与报价。

## 授权与联系

本项目默认基于 [AGPL-3.0 License](LICENSE) 开源，商业闭源授权见 [`LICENSE-COMMERCIAL.md`](LICENSE-COMMERCIAL.md)；商业定制与私有化交付请邮件联系。

- 邮箱：[itxinfei@gmail.com](mailto:itxinfei@gmail.com)
- QQ：747011882 · QQ 群：[661543188](https://qm.qq.com/cgi-bin/qm/qr?k=gNgch-wCkfUu-QbI7DZSudrax2BN7vY0)
- 微信公众号：心飞为你飞（扫码关注）

<p align="center"><img src="wechat-qr.jpg" alt="心飞为你飞 公众号二维码" width="150"/></p>

- Gitee：[gitee.com/itxinfei/itxinfei-eldercare](https://gitee.com/itxinfei/itxinfei-eldercare)
- GitHub：[github.com/itxinfei/itxinfei-eldercare](https://github.com/itxinfei/itxinfei-eldercare)

---

## FAQ

**AGPL-3.0 和普通 Apache-2.0 / MIT 有什么区别？**
AGPL-3.0 是强 Copyleft 许可：即使只通过网络提供服务（SaaS），也必须向用户提供修改后的完整源码，衍生作品同样以 AGPL 授权；Apache-2.0 / MIT 无此网络开源义务。本仓默认 AGPL-3.0，若需闭源商用可购买商业许可（见 [`LICENSE-COMMERCIAL.md`](LICENSE-COMMERCIAL.md)）。

**为什么主 SQL 有 69 张表却没有 INSERT？**
[`itxinfei-eldercare.sql`](itxinfei-eldercare.sql) 是表结构脚本（纯 DDL），种子数据与引擎初始化分散在 `_seed_o.sql`、`flowable_fix*.sql`、`init-xxl-job.sql` 等脚本和[部署文档](部署文档.md)中；首次部署请按部署文档顺序建库、导表并初始化，不要只导入主 SQL 就期待完整演示数据。

**后端、后台前端端口分别是多少？**
后端 `itxinfei-eldercare-web` 端口 **9995**（`application.yml`，Redis 6379 是中间件端口）；管理后台 Vite 开发服务端口 **3001**；生产 admin 由 Nginx 容器提供（compose 中映射 80）。

**管理后台用的是 Element Plus 吗？**
不是。admin 工程使用 **TDesign Vue Next 1.21.0**（`tdesign-vue-next` + `tdesign-icons-vue-next`），配合 Vue 3.5 + Vite 8 + TypeScript + Pinia；不要按 Element Plus 组件写法直接套用。

**UniApp 家属端怎么运行？**
该工程是 HBuilderX + uni-app Vue3 结构（`pages.json` / `manifest.json` / `App.vue` / `main.js`）。可用 HBuilderX 打开运行到 H5 或微信小程序，也可在工程目录执行 `npm run dev:h5`、`npm run dev:mp-weixin`；微信小程序发布需微信开发者工具上传。`docs/demo/staff` 照护端目前是静态演示，不是独立可构建工程。

**family / staff 演示端和 UniApp 工程是什么关系？**
`docs/demo/family`、`docs/demo/staff` 是官网静态 mock 演示（访问码 `itxinfei`），用于快速看界面；可构建的 UniApp 工程是 `project-itxinfei-eldercare-xcx-uniapp-java`（家属端，name=`itxinfei-eldercare-app`）。照护端的完整移动工程未在本仓单独提供。

**这是微服务吗？为什么没有 Nacos / 网关？**
不是。本仓是 Spring Boot 单体应用，只有 `EldercareApplication` 一个启动类，6 个 Maven 模块是代码分层；因此不使用 Spring Cloud / Nacos，本地启动更简单。

**Flowable 和 XXL-Job 是必须的吗？**
核心业务编译不强制要求外部引擎，但运行工作流审批需要 Flowable 表与引擎配置，定时任务需要 XXL-Job 调度中心（`init-xxl-job.sql` 初始化）；若暂不使用相关功能，可先聚焦核心业务与后台界面。

**部署文档里的 172.168.20.222 和 192.168.20.88 是什么关系？**
`部署文档.md` 中的 `172.168.20.222`、MySQL 8.0、Redis 6.x、xxl-job-admin 2.3.0 是该文档编写时的历史示例；`192.168.20.88` 是心飞统一运行环境（版本以全局部署手册为准）。二者不是同一套环境，实际部署请以目标机器与全局版本基线为准，不要直接照搬文档 IP。

**演示账号是什么？**
静态演示站三端（admin / family / staff）均预填 `admin / 123456`，仅用于前端 mock 登录；接入后端后以 security 模块与数据库用户体系为准。

**仓库根目录那么多 `.log` / `.sql` / 目录是做什么的？**
根目录的 `cc*.log`、`pkg*.log`、`_ddl.sql`、`_q.sql`、`.db_tables*.txt`、`xfyl-sql.zip`、`_bak/` 及各类 AI 工具配置目录属于历史过程 / 备份文件，不是正式交付物；正式资产以本文「文档与资源」表列出的源码、SQL、`docs/` 与部署文档为准。

---

## 参与贡献

Issue 与 PR 都欢迎，方向先在 Issue 里聊清楚再动手。主分支统一为 `master`（不使用 `main`）；提交信息遵循 Conventional Commits（`type(scope): 中文简述`）。后端改动后在根目录执行 `mvn -DskipTests clean compile`，管理后台改动在 admin 工程执行 `npm run build`（含 `vue-tsc` 类型检查），UniApp 端按 HBuilderX / `npm run build:h5` 构建。提交 PR 即表示你有权贡献该代码并同意项目的 AGPL-3.0 / 商业双许可条款。详见 [`CONTRIBUTING.md`](CONTRIBUTING.md) 与 [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md)。

---

<p align="center"><sub>心飞养老 · JDK 25 · Spring Boot 4.0.10 · MyBatis-Plus 3.5.18.1 · Flowable 7.2.0 · AGPL-3.0 + 商业双许可</sub></p>