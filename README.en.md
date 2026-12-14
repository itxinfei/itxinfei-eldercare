# Xinfei Eldercare (itxinfei-eldercare)

[中文](README.md) · English

The complete business of a care home, from admission to discharge: the admin console is used by facility staff, the family app shows the resident, takes payments and orders services. Both share one set of APIs under different permission models — the console can change data, the family side only sees its own.

> This is a software project, not a description of a real care home. Facility details, resident records and fee data in the repository are demo data, and the facility names and sizes do not point at any real entity.

## Two ends

**Admin console (Vue 3 + TDesign)**

- Visits and reception, admission and discharge, resident records
- Care service records, service dispatch, shift scheduling
- Bills, deposits, payment records
- Leave and outing approval (Flowable workflow)
- Health data records with anomaly alerts
- Rooms and beds
- Dashboards

**Family app (uni-app mini program)** — view the resident's record and status in the facility, pay fees, order services.

## Tech stack

Spring Boot 4.0.10, JDK 25, Spring Security, MyBatis-Plus 3.5.18.1 (Boot 4 starter), PageHelper 6.1.1, Druid 1.2.28, Redis 8.10.3, Redisson 4.8.0, Flowable 7.2.0, XXL-JOB 3.5.0, Aliyun OSS 3.17.4, Aliyun IoT (AMQP, hardware integration), WeChat Pay 0.4.7, springdoc-openapi 3.1.1.

## Requirements

JDK 25 (bytecode target 25), Maven 3.6+ with access to the Flowable repository, MySQL 8.4.13 (scripts use `utf8mb4_0900_ai_ci`; 5.7 fails on import), Redis 8.10.3, Node.js for the frontend build.

## License

This project is dual-licensed. It is free under the GNU AGPL-3.0 (see [LICENSE](LICENSE)) for use, modification and distribution, including commercial use; if you provide the software as a network service, you must release the corresponding modified source code under AGPL-3.0 Section 13. Closed-source commercial use requires a commercial license — see [LICENSE-COMMERCIAL.md](LICENSE-COMMERCIAL.md).

## Contact

Questions, bug reports, cooperation and commercial licensing — reach me directly:

- Email: [itxinfei@gmail.com](mailto:itxinfei@gmail.com)
- QQ: 747011882 · QQ group: [661543188](https://qm.qq.com/cgi-bin/qm/qr?k=gNgch-wCkfUu-QbI7DZSudrax2BN7vY0)
- WeChat official account: 心飞为你飞 · scan to follow
  <img src="wechat-qr.jpg" alt="Xinfei WeChat official account QR code" width="160">
- Gitee: [gitee.com/itxinfei](https://gitee.com/itxinfei) · GitHub: [github.com/itxinfei](https://github.com/itxinfei)