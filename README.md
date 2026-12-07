# 短信平台

> 公司内部多业务共用的短信平台：统一接入厂商通道，提供发送侧防护、回执补偿、用量统计与管理端。

## 📋 目录

- [项目简介](#项目简介)
- [下一步规划](#下一步规划)
- [界面预览](#界面预览)
- [技术栈](#技术栈)
- [项目结构](#项目结构)
- [环境要求](#环境要求)
- [快速开始](#快速开始)
- [配置说明](#配置说明)
- [部署指南](#部署指南)
- [API 文档](#api-文档)
- [常见问题](#常见问题)

## 项目简介

业务系统不直连短信厂商，统一通过平台发送。平台负责通道适配与故障切换、模板/签名映射、频控与黑名单、发码前人机校验、托管验证码、回执补偿与状态查询、用量统计。

### 核心功能

- [x] OpenAPI 签名鉴权（HMAC-SHA256 + 时间戳 + nonce）与 requestId 幂等
- [x] 应用、模板、通道、黑名单管理
- [x] 单条发送：一次性令牌、黑名单、频控矩阵、模板校验、路由与故障切换
- [x] 批量发送：逐条预检、营销时间窗挂起、Worker 领取发送、批次汇总回调
- [x] 行为轨迹验证码（AJ-Captcha）与一次性发送令牌（Redis）
- [x] 托管验证码：生成、存储、校验、失败限次、审计
- [x] 回执补偿（pull）；业务 webhook 回调代码已就绪，因缺少 callbackSecret 录入入口当前不投递
- [x] Redis 当日计数、日聚合统计与管理端看板（看板只读日聚合，今日数据次日可见）
- [x] Java 8 SDK（`sms-platform-client`）

## 下一步规划

一期代码已落地，未完成的设计项与代码缺陷已整理为差距收敛计划：`docs/superpowers/plans/2026-11-30-sms-platform-gap-closure.md`（本地文档，当前未纳入 Git）。设计与裁决见 `docs/superpowers/specs/2026-11-28-sms-platform-design.md` §17。

| 阶段 | 重点 | 状态 |
| --- | --- | --- |
| M1（P0） | 回调密钥入口与投递、回调 5 次重试（含 6h）、统计口径修正、`captchaMode=OPTIONAL` 真正可选 | 待开发 |
| M2（P1） | 频控拒绝不占配额、实时统计与渠道/失败 TopN、告警与频控日志、号码白名单、管理端审计 | 待开发 |
| M3（P1） | 雪花 ID 基础设施（新增表）、类型隔离与通道 QPS、模板变量长度/字符集校验 | 待开发 |
| M4（P2） | Excel 导出、应用允许类型、配额 DB 对账、SDK 状态/批次查询、验证码审计清理 | 待开发 |

已确认：新增表用雪花 ID（存量表保持 `AUTO_INCREMENT`）；导出用 Apache POI 生成 `.xlsx`；厂商 push 回执本轮不排期；管理端账号仅 ADMIN/VIEWER；白名单一期只做全局。数据库脚本 V5 已执行，V6+ 随对应任务执行。

## 界面预览

管理端（`sms-platform-admin`）主要页面：

**登录页**

![管理端登录页](assets/首页.png)

**用量统计**：按应用查看发送总量、成功率与近 7 天趋势。

![用量统计看板](assets/用量统计.png)

**发送记录**：按应用、状态、日期筛选，查看每条消息的最终状态与错误信息。

![发送记录列表](assets/发送记录.png)

**新建应用**：配置验证码模式、QPS 上限、日配额、IP 白名单、路由策略与回调地址。

![新建应用弹窗](assets/新建应用.png)

## 技术栈

| 分类 | 技术 | 版本 |
| --- | --- | --- |
| 语言 | JDK | 17（SDK 模块为 8） |
| 后端框架 | Spring Boot | 3.3.5 |
| ORM | MyBatis Spring Boot Starter | 3.0.3 |
| 数据库 | MySQL | 8.0 |
| 缓存 | Redis | 7 |
| 分布式锁 | ShedLock | 5.16.0 |
| 人机校验 | AJ-Captcha | 1.4.0 |
| 前端框架 | Vue 3 + TypeScript | 3.5.x |
| UI 组件库 | Element Plus | 2.9.x |
| 图表 | ECharts | 5.5.x |
| 前端构建 | Vite | 6.x |
| SDK HTTP 客户端 | Apache HttpClient | 4.5.14 |

## 项目结构

```text
sms-platform/                        # 仓库根：不是 Maven 工程，不放 pom.xml
├── sms-platform-parent/             # 后端 Maven 聚合根，mvn 在此目录执行
│   ├── pom.xml                      # parent：聚合 common / framework / server
│   ├── sms-platform-common/         # 响应体、异常、常量、枚举、工具、通道 SPI
│   ├── sms-platform-framework/      # 安全、幂等、加密、Redis、Web 全局配置与全局异常
│   └── sms-platform-server/         # 启动类与业务模块（app/auth/send/batch/...）
├── sms-platform-client/             # Java 8 SDK，发布到公司 Maven 私服
├── sms-platform-admin/              # Vue3 + Element Plus 管理端
├── docs/                            # 设计文档与实施计划
│   └── db/                          # 人工执行的建表/变更脚本（应用启动不执行）
└── assets/                          # README 界面截图
```

## 环境要求

- JDK 17 及以上（`maven.compiler.release=17`；SDK 模块为 8）
- Maven 3.8+
- MySQL 8.0
- Redis 7
- Node.js 20+（管理端构建）
- Docker（仅集成测试使用 Testcontainers，运行应用本身不需要）

> **Windows 终端编码**：本项目文件均为 UTF-8，终端需使用 65001 代码页（cmd 中先执行 `chcp 65001`），否则应用日志与 MySQL 客户端中文会显示乱码。VSCode 集成终端已通过 `.vscode/settings.json` 自动切换；Maven 构建输出已由 `sms-platform-parent/.mvn/jvm.config` 统一为 UTF-8。

## 快速开始

### 1. 初始化数据库（人工执行，顺序不可颠倒）

```bash
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V1__init.sql
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V2__widen_app_key.sql
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V3__spec_alignment.sql
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V4__comments.sql
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V5__comment_fix.sql
```

脚本按版本号只增量追加，已执行过的脚本不要重复执行；`docs/db/` 下的历史脚本不做修改。V4 补齐全部表注释与字段注释（含 V3 执行时因客户端字符集问题产生的乱码注释修正）；V5 修正黑名单 `type_scope`/`phone_hash` 两处与实际实现不符的注释。

### 2. 准备环境变量

先生成主密钥（32 字节 base64）：

```bash
openssl rand -base64 32
```

默认配置已可直接启动（数据库 root/123456、内置开发主密钥、管理员 admin/Admin@123456）；非默认环境再按 [配置说明](#配置说明) 用环境变量覆盖。

### 3. 启动后端

```bash
cd sms-platform-parent
mvn install                # 首次需把 common/framework 装进本地仓库；改动这两个模块后重跑一次
mvn -pl sms-platform-server spring-boot:run
```

也可以在 IDE 里直接启动 `.vscode/launch.json` 的 `SmsPlatformApplication`（`projectName` 为 `sms-platform-server`，无需先 `install`）。

默认端口 `8089`，健康检查 `http://localhost:8089/actuator/health`。首次启动且 `sys_user` 表为空时，会用 `SMS_ADMIN_INIT_USERNAME` / `SMS_ADMIN_INIT_PASSWORD`（默认 `admin` / `Admin@123456`）创建管理员；生产环境务必通过环境变量覆盖初始密码。

### 4. 启动管理端

```bash
cd sms-platform-admin
npm install
npm run dev
```

开发服务器 `http://localhost:5173`，`/admin` 与 `/openapi` 代理到 `http://localhost:8089`。

### 5. 安装 SDK（可选）

```bash
cd sms-platform-parent
mvn -pl :sms-platform-client install
```

用法与对接示例见 [SDK 与对接指南](sdk-integration.md)。

## 配置说明

| 配置项 | 说明 | 默认值 |
| --- | --- | --- |
| `SMS_DB_URL` | MySQL 连接串 | `jdbc:mysql://localhost:3306/sms?...` |
| `SMS_DB_USERNAME` | 数据库用户名 | `root` |
| `SMS_DB_PASSWORD` | 数据库密码 | `123456` |
| `SMS_REDIS_HOST` | Redis 地址 | `localhost` |
| `SMS_REDIS_PORT` | Redis 端口 | `6379` |
| `SMS_MASTER_KEY` | AES-256 主密钥（base64，32 字节） | 内置开发密钥，生产必须用环境变量覆盖 |
| `SMS_PHONE_PEPPER` | 手机号哈希盐 | `dev-pepper` |
| `SMS_ADMIN_INIT_USERNAME` | 首次启动（用户表为空时）创建的管理员账号 | `admin` |
| `SMS_ADMIN_INIT_PASSWORD` | 管理员初始密码，生产必须覆盖 | `Admin@123456` |

## 部署指南

```bash
cd sms-platform-parent
mvn package
cd ..
java -jar sms-platform-parent/sms-platform-server/target/sms-platform-server-0.1.0-SNAPSHOT.jar
```

多实例部署时，两个实例共用同一个 MySQL 与 Redis；ShedLock 依赖数据库表 `shedlock` 保证定时任务单实例执行。当前日志输出到控制台。

## API 文档

接口契约以 [设计文档](docs/superpowers/specs/2026-11-28-sms-platform-design.md) 的「对接方式」章节为准。在线接口文档（Knife4j）尚未接入。

业务接入实践（SDK 用法、带/不带人机校验的完整流程、HTTP 直调签名与错误码）见 [SDK 与对接指南](sdk-integration.md)。

## 常见问题

**Q: 集成测试启动失败，提示连接 Testcontainers 或 Docker？**
A: 集成测试使用 Testcontainers 启动 MySQL/Redis，需要本机 Docker 可用；默认 `mvn test` 会跳过 `integration` 组。

**Q: 管理端接口 404？**
A: 开发代理默认指向 `http://localhost:8089`，后端端口不一致时修改 `sms-platform-admin/vite.config.ts` 的 `proxy`。

**Q: 启动时报 `sms.crypto.master-key must be 32 bytes base64`？**
A: 用 `openssl rand -base64 32` 重新生成并设置 `SMS_MASTER_KEY`，不要使用明文短语。
