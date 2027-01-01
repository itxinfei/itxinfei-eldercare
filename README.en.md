<p align="center"><img src="docs/brand/banner.png" alt="ITXINFEI ELDERCARE" width="100%"/></p>

<h1 align="center">ITXINFEI Eldercare</h1>

<p align="center">
  <b>A complete smart-care-home management system from admission to discharge: admin console for staff, family mini-program for relatives, mobile end for caregivers</b><br/>
  Backend Spring Boot 4.0.10 / JDK 25; admin console Vue 3 + TDesign; family and staff ends built with UniApp; original code dual-licensed under AGPL-3.0
</p>

<p align="center">
  <b>GitHub Pages</b>　
  <a href="https://itxinfei.github.io/itxinfei-eldercare/"><b>🌐 Website</b></a> ·
  <a href="https://itxinfei.github.io/itxinfei-eldercare/demo/admin/"><b>🖥 Admin Console</b></a> ·
  <a href="https://itxinfei.github.io/itxinfei-eldercare/demo/family/"><b>👨‍👩‍👧 Family End</b></a> ·
  <a href="https://itxinfei.github.io/itxinfei-eldercare/demo/staff/"><b>🩺 Care Staff End</b></a>
</p>

<p align="center">
  <b>Cloudflare</b>　
  <a href="https://itxinfei-eldercare.pages.dev/"><b>🌐 Website</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/admin/"><b>🖥 Admin Console</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/family/"><b>👨‍👩‍👧 Family End</b></a> ·
  <a href="https://itxinfei-eldercare.pages.dev/demo/staff/"><b>🩺 Care Staff End</b></a>
</p>

<p align="center">
  <a href="https://gitee.com/itxinfei/itxinfei-eldercare" target="_blank">Gitee</a> ·
  <a href="https://github.com/itxinfei/itxinfei-eldercare" target="_blank">GitHub</a> ·
  <a href="https://gitee.com/itxinfei/itxinfei-eldercare/releases">Releases</a>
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

<p align="center">English · <a href="README.md">简体中文</a></p>

<p align="center"><sub>The demo sites use static mock data and are not connected to a real backend. Entry access code: <code>itxinfei</code> (same on Cloudflare and GitHub Pages); demo account <code>admin / 123456</code> is prefilled. The full backend must be deployed locally per Running (backend port 9995); the family and staff ends are UniApp mini-programs/H5. GitHub Pages is the backup mirror.</sub></p>

<p align="center">
  <a href="#what-it-is">What it is</a> ·
  <a href="#product-ends">Product ends</a> ·
  <a href="#tech-stack">Tech stack</a> ·
  <a href="#running">Running</a> ·
  <a href="#security">Security</a> ·
  <a href="#demo-and-screenshots">Demo</a> ·
  <a href="#license">License</a> ·
  <a href="#contact">Contact</a>
</p>

---

> This is a software project, not a description of a real care home. Facility details, resident records and fee data in the repository are demo data, and the facility names and sizes do not point at any real entity.

## What it is

A complete business system from admission to discharge: the admin console is used by facility staff, the family end runs in a mini-program to view residents, pay fees and order services. Both ends share one set of APIs under different permission models — the console can change data, the family side only sees its own.

### 60 seconds: pain points → solutions

| Concern | How itxinfei-eldercare solves it |
| --- | --- |
| Admission, care, fees and health data scattered across systems with repeated entry | One console covering visits, admission/discharge, care, bills and a dashboard |
| Families must call nurses to check on elders | Family mini-program for records, bills, service orders and leave requests |
| Leave / outing / discharge approval flows change often | Flowable workflow engine; change configuration instead of code |
| Delayed detection of abnormal elder health | Aliyun IoT integration for health records and anomaly alerts |
| Mixed admin/family permissions are a risk | Shared APIs with separated permission models; family end sees only its own data |

## Product ends

<p align="center">
  <img src="docs/images/心飞-架构图@2x.png" alt="ITXINFEI Eldercare functional architecture" width="820">
</p>

The panorama above: family end (mini-program) on the left, admin console (visits, admission/discharge, care, finance, permissions, smart monitoring) in the middle, and integrated third-party systems (WeChat Pay, object storage, workflow engine, Aliyun IoT) on the right.

### Admin console (Vue 3 + TDesign)

- Visits and reception, admission and discharge, resident records
- Care service records, service dispatch, shift scheduling
- Bills, deposits, payment records
- Leave and outing approval (Flowable workflow)
- Health data records with anomaly alerts
- Rooms and beds management
- Dashboards

### Family end (UniApp mini-program)

- View the resident's record and status in the facility
- Online payment and bill viewing
- Service ordering and leave applications
- Communication with care staff

## Tech stack

| Layer | Choice |
|---|---|
| Backend | Spring Boot 4.0.10, JDK 25, Spring Security |
| Persistence | MyBatis-Plus 3.5.18.1 (Boot 4 starter), PageHelper 6.1.1, Druid 1.2.28 |
| Cache | Redis 8.10.3, Redisson 4.8.0 |
| Workflow | Flowable 7.2.0 |
| Scheduling | XXL-JOB 3.5.0 |
| Cloud | Aliyun OSS 3.17.4, Aliyun IoT (AMQP, hardware integration) |
| Payment | WeChat Pay 0.4.7 |
| API docs | springdoc-openapi 3.1.1 (Swagger UI) |
| Frontend | Vue 3 + TypeScript + Vite + TDesign; UniApp for the mini-program |

Flowable is chosen over a hand-written state machine because leave, outing and discharge flows change — adjusting an approval level is cheaper as configuration than as code.

## Key numbers

Structure/version statistics from the current mainline (excluding archived sources), not load-test data:

- **6** backend Maven modules (common / framework / security / pay / service / web)
- **787** Java source files
- **164** deduplicated `CREATE TABLE` statements
- **346** Vue/TSX frontend source files across the admin and UniApp projects
- Backend baseline **Spring Boot 4.0.10 / JDK 25**, integrating 10+ components (Redis, Flowable, XXL-JOB, Aliyun OSS/IoT, WeChat Pay, etc.)

## Requirements

| Item | Requirement | Notes |
|---|---|---|
| JDK | 25 | Bytecode target 25; `<release>25</release>` configured; build machine must use JDK 25 |
| Maven | 3.6+ | Must reach the Flowable repository |
| MySQL | 8.4.13 | Scripts use `utf8mb4_0900_ai_ci`; 5.7 fails on import |
| Redis | 8.10.3 | — |
| Node | 24.16.0 | Frontend build (unified across the repo, see `.nvmrc`) |

MySQL version is a hard gate, not a suggestion. Importing into 5.7 fails on SQL execution with an error unrelated to charset, which is easy to chase.

## Running

Frontend and backend live in the same repository: a Maven multi-module backend, frontend under `itxinfei-eldercare-ui/`.

```bash
git clone https://gitee.com/itxinfei/itxinfei-eldercare.git
cd itxinfei-eldercare

# Configuration files are not tracked; only a sanitized template is provided
cp itxinfei-eldercare-web/src/main/resources/application-example.yml \
   itxinfei-eldercare-web/src/main/resources/application.yml

mvn clean package -DskipTests
java -jar itxinfei-eldercare-web/target/itxinfei-eldercare-web.jar
```

Fill `application.yml` with the datasource, Redis, JWT secret (`itxinfei-eldercare.framework.jwt.base64-encoded-secret-key`), Aliyun OSS/IoT and WeChat mini-program appId/appSecret. Prefer environment variables over plaintext.

Backend port `9995`; API docs at `http://localhost:9995/swagger-ui/index.html`.

Admin frontend:

```bash
cd itxinfei-eldercare-ui/project-itxinfei-eldercare-admin-vue3-java
npm install
npm run dev
```

The family mini-program is under `itxinfei-eldercare-ui/project-itxinfei-eldercare-xcx-uniapp-java/`; open it with HBuilderX, choose "Release → WeChat Mini Program", and the output lands in `mp-weixin`.

Production deployment (MySQL database, Redis, xxl-job-admin, Docker orchestration, Nginx, mini-program release) is documented in [部署文档.md](./部署文档.md). The database name `itxinfei-eldercare-auth` contains a hyphen — wrap it in backticks in the CREATE DATABASE statement.

## Project structure

```
itxinfei-eldercare/
├── itxinfei-eldercare-common      unified response, base classes, exceptions, utilities
├── itxinfei-eldercare-framework  config, interceptors, OSS / Swagger / MyBatis integration
├── itxinfei-eldercare-security    authentication and JWT
├── itxinfei-eldercare-pay         WeChat scan payment
├── itxinfei-eldercare-service     business logic and MyBatis mappings
├── itxinfei-eldercare-web         REST APIs and startup entry
└── itxinfei-eldercare-ui          admin console (Vue3) + family end (UniApp)
```

## Security

- **Real secrets are never committed** — `application.yml` is in `.gitignore`; only `application-example.yml` is tracked.
- **Create configuration after cloning** — fill in your own secrets; do not reuse any example values.
- **Never paste real secrets into Issues or PRs**.
- **If a secret ever enters the repository** — rotate it at Aliyun RAM / WeChat Open Platform and rewrite Git history.

## Demo and screenshots

The online demo (`docs/demo/`) uses static mock data and is not connected to a real backend. Three ends are available on both GitHub Pages and Cloudflare:

- Website: <https://itxinfei.github.io/itxinfei-eldercare/>
- Admin console: `/demo/admin/`
- Family end: `/demo/family/`
- Care staff end: `/demo/staff/`

Entry access code `itxinfei`; demo account `admin / 123456` is prefilled.

> The following are real screenshots of the repository's online demo (static mock data, no real backend), captured with Chrome on 2026-12-15 without retouching.

<div align="center">
<img src="docs/screenshots/demo-admin-01.png" alt="Admin console · dashboard" width="100%">
</div>

<p align="center"><sub>Admin console · dashboard</sub></p>

<div align="center">
<img src="docs/screenshots/demo-admin-02.png" alt="Admin console · resident records" width="100%">
</div>

<p align="center"><sub>Admin console · resident records</sub></p>

<div align="center">
<img src="docs/screenshots/demo-admin-03.png" alt="Admin console · care plan" width="100%">
</div>

<p align="center"><sub>Admin console · care plan</sub></p>

<div align="center">
<img src="docs/screenshots/demo-admin-04.png" alt="Admin console · alert center" width="100%">
</div>

<p align="center"><sub>Admin console · alert center</sub></p>

## Boundary

- The online demo is mock data and does not request a real backend; Aliyun IoT, WeChat Pay and object storage require real accounts and keys, and the repository contains no credentials.
- No load-test report or performance figures are provided; the numbers above are structure and version statistics, not performance data.
- Screenshots currently focus on the functional architecture; real system UI screenshots are not yet included, and the architecture diagram is not presented as a UI screenshot.
- Intended for learning and secondary development; a security audit and compliance assessment are required before production deployment.

## License

This project is dual-licensed. It is free under the GNU AGPL-3.0 (see [LICENSE](./LICENSE)) for use, modification and distribution, including commercial use; if you provide the software as a network service, you must release the corresponding modified source code under AGPL-3.0 Section 13. Closed-source commercial use requires a commercial license — see [LICENSE-COMMERCIAL.md](./LICENSE-COMMERCIAL.md).

| Use case | License choice |
|---|---|
| Personal study, research, teaching, graduation projects | AGPL-3.0, free |
| Own development, test and demo environments | AGPL-3.0, free |
| Production deployment, commercial operation | AGPL-3.0 (publish modified source) or commercial license (closed source) |
| Network service (SaaS, private delivery, resale of derivatives, paid work) | AGPL-3.0 (publish modified source) or commercial license (closed source) |

## Contact

Questions, bug reports, cooperation and closed-source commercial licensing — reach me directly:

- Email: [itxinfei@gmail.com](mailto:itxinfei@gmail.com)
- QQ: 747011882 · QQ group: [661543188](https://qm.qq.com/cgi-bin/qm/qr?k=gNgch-wCkfUu-QbI7DZSudrax2BN7vY0)
- Personal homepage: [https://itxinfei.github.io](https://itxinfei.github.io) (scan to visit)
  <img src="wechat-qr.jpg" alt="ITXINFEI personal homepage QR code" width="160">
- Gitee: [gitee.com/itxinfei](https://gitee.com/itxinfei) · GitHub: [github.com/itxinfei](https://github.com/itxinfei)
