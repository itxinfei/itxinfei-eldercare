<div align="center">

<img src="docs/images/logo.png" alt="心飞养老院智慧管理系统" width="300"/>

# 心飞养老院智慧管理系统（xfyl）

从长者入住到退住的完整业务系统：管理后台给院方员工用，家属端在小程序里看老人、缴费、下单服务。

<p>
  <img alt="Java" src="https://img.shields.io/badge/Java-25-orange"/>
  <img alt="Spring Boot" src="https://img.shields.io/badge/Spring_Boot-4.1.1-brightgreen"/>
  <img alt="MySQL" src="https://img.shields.io/badge/MySQL-8.0.33-blue"/>
  <img alt="Vue3" src="https://img.shields.io/badge/Vue_3-TDesign-42b883"/>
  <img alt="Flowable" src="https://img.shields.io/badge/Flowable-7.2.0-orange"/>
  <img alt="Redis" src="https://img.shields.io/badge/Redis-6.x-red"/>
</p>

</div>

> 这是软件项目，不是某家真实养老院的介绍。仓库内的机构信息、长者档案、费用数据全部为演示数据，机构名称与规模描述不指向任何真实主体。

## 两端

**管理后台**（Vue 3 + TDesign，给员工用）

- 来访与接待、入住与退住、在住长者档案
- 护理服务记录、服务派单、排班
- 费用账单、押金、缴费记录
- 请假与外出审批（Flowable 工作流）
- 健康数据记录、异常提醒
- 房间与床位管理
- 数据看板

**家属端**（UniApp 小程序）

- 查看老人档案与在院情况
- 在线缴费、查看账单
- 服务下单、请假申请
- 与护理人员沟通

两端共用一套接口，权限模型不同：后台能改数据，家属端只能看自己的。

## 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Spring Boot 4.1.1、JDK 25、Spring Security |
| 持久 | MyBatis-Plus 3.5.17（Boot4 starter）、PageHelper 6.1.1、Druid 1.2.28 |
| 缓存 | Redis 6.x、Redisson 4.8.0 |
| 工作流 | Flowable 7.2.0 |
| 调度 | XXL-JOB 3.5.0 |
| 云 | 阿里云 OSS 3.17.4、阿里云 IoT（AMQP，对接硬件） |
| 支付 | 微信支付 0.4.7 |
| 文档 | springdoc-openapi 3.1.1（Swagger UI） |
| 前端 | Vue 3 + TypeScript + Vite + TDesign；小程序用 UniApp |

工作流引擎选 Flowable 而不是自己写状态机，是因为请假、外出、退住这些流程会改——院方换个审批层级，改配置比改代码便宜。

## 环境要求

| 项 | 要求 | 说明 |
|---|---|---|
| JDK | **25** | 字节码目标 25，`<release>25</release>` 已配置，构建机必须是 JDK 25 |
| Maven | 3.6+ | 需能访问 Flowable 专用仓库 |
| MySQL | **8.0** | 脚本用 `utf8mb4_0900_ai_ci` 排序规则，**5.7 导入直接报错** |
| Redis | 6.x | — |
| Node | 16.20.0 | 前端构建 |

MySQL 版本这条不是建议，是硬门槛。用 5.7 建库会在导入 SQL 时失败，报的错还跟字符集无关，容易查半天。

## 跑起来

前后端同仓：后端 Maven 多模块，前端在 `xfyl-ui/`。

```bash
git clone https://gitee.com/itxinfei/xfyl.git
cd xfyl

# 配置文件不入库，只有脱敏模板
cp xfyl-web/src/main/resources/application-example.yml \
   xfyl-web/src/main/resources/application.yml

mvn clean package -DskipTests
java -jar xfyl-web/target/xfyl-web.jar
```

`application.yml` 里要填：数据源、Redis、JWT 密钥（`xfyl.framework.jwt.base64-encoded-secret-key`）、阿里云 OSS 与 IoT、微信小程序 appId/appSecret。能走环境变量就别写明文。

后端端口 `9995`，接口文档 `http://localhost:9995/swagger-ui/index.html`。

前端：

```bash
cd xfyl-ui/project-xfyl-admin-vue3-java
npm install
npm run dev
```

家属端小程序在 `xfyl-ui/project-xfyl-xcx-uniapp-java/`，用 HBuilderX 打开，「发行 → 微信小程序」，产物在 `mp-weixin`。

生产部署（MySQL 建库、Redis、xxl-job-admin、Docker 编排、Nginx、小程序发布）见仓库根的[部署文档.md](./部署文档.md)。库名 `xfyl-auth` 带连字符，建库语句里记得加反引号。

## 工程结构

```
xfyl-common      统一响应、基类、异常体系、工具类
xfyl-framework   配置、拦截器、OSS / Swagger / MyBatis 集成
xfyl-security    权限认证、JWT
xfyl-pay         微信扫码支付
xfyl-service     业务逻辑与 MyBatis 映射
xfyl-web         RESTful 接口与启动入口
xfyl-ui          管理后台（Vue3）+ 家属端（UniApp）
```

## 安全

- 真实密钥不入库。`application.yml` 在 `.gitignore` 里，仓库只有 `application-example.yml`
- 克隆后自行创建配置文件，填自己的密钥
- 不要把含真实密钥的配置贴到 Issue 或 PR
- 若密钥曾误入仓库，去阿里云 RAM、微信公众平台轮换，并清理 Git 历史

## 许可证

Apache-2.0，见 [LICENSE](./LICENSE)。

## 联系

仓库 [gitee.com/itxinfei/xfyl](https://gitee.com/itxinfei/xfyl) ｜ QQ 747011882 ｜ 邮箱 747011882@qq.com
