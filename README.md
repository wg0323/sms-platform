# 短信平台

> 公司内部多业务共用的短信平台：统一接入厂商通道，提供发送侧防护、回执补偿、用量统计与管理端。

## 📋 目录

- [项目简介](#项目简介)
- [界面预览](#界面预览)
- [技术栈](#技术栈)
- [项目结构](#项目结构)
- [环境要求](#环境要求)
- [快速开始](#快速开始)
- [配置说明](#配置说明)
- [部署指南](#部署指南)
- [常见问题](#常见问题)

## 项目简介

业务系统不直连短信厂商，统一通过平台发送。平台负责通道适配与故障切换、模板/签名映射、频控与黑名单、发码前人机校验、托管验证码、回执补偿与状态查询、用量统计。

一期代码已落地。接口契约、设计裁决与差距收敛计划记录在本地 `docs/superpowers/`，该目录未纳入 Git；业务系统的接入示例见 [SDK 与对接指南](sdk-integration.md)。

### 核心功能

- √ OpenAPI 签名鉴权（HMAC-SHA256 + 时间戳 + nonce）与 requestId 幂等
- √ 应用、模板、通道、黑名单管理
- √ 单条发送：一次性令牌、黑名单、频控矩阵、模板校验、路由与故障切换
- √ 批量发送：逐条预检、营销时间窗挂起、Worker 领取发送、批次汇总回调
- √ 行为轨迹验证码（AJ-Captcha）与一次性发送令牌（Redis）
- √ 托管验证码：生成、存储、校验、失败限次、审计
- √ 回执补偿（pull）；业务 webhook 回调代码已就绪，因缺少 callbackSecret 录入入口当前不投递
- √ Redis 当日计数、日聚合统计与管理端看板（看板只读日聚合，今日数据次日可见）
- √ Java 8 SDK（`sms-platform-client`）
- 回调密钥录入与 webhook 投递、回调失败 5 次重试（规划中）
- 实时统计与渠道/失败 TopN、号码白名单、管理端审计（规划中）
- Excel 导出、应用允许类型、SDK 状态与批次查询（规划中）

## 界面预览

管理端（`sms-platform-admin`）的登录、统计、发送记录与应用配置页面。

### 管理后台

| 登录页 | 用量统计 |
| ---- | ---- |
| <img src="assets/admin-login.png" width="420" alt="管理端登录页：账号密码输入与登录按钮" /> | <img src="assets/admin-stats.png" width="420" alt="用量统计看板：按应用查看发送总量、成功率与近 7 天趋势" /> |

| 发送记录 | 新建应用 |
| ---- | ---- |
| <img src="assets/admin-records.png" width="420" alt="发送记录列表：按应用、状态、日期筛选及每条消息的最终状态" /> | <img src="assets/admin-app-create.png" width="420" alt="新建应用弹窗：验证码模式、QPS 上限、日配额、IP 白名单与路由策略" /> |

## 技术栈

| 分类 | 技术 | 版本 |
| ---- | ---- | ---- |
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
│   ├── pom.xml                      # parent：聚合 common / framework / server / client
│   ├── sms-platform-common/         # 响应体、异常、常量、枚举、工具、通道 SPI
│   ├── sms-platform-framework/      # 安全、幂等、加密、Redis、Web 全局配置与全局异常
│   └── sms-platform-server/         # 启动类与业务模块（app/auth/send/batch/...）
├── sms-platform-client/             # Java 8 SDK，发布到公司 Maven 私服
├── sms-platform-admin/              # Vue3 + Element Plus 管理端
├── docs/                            # 本地设计文档与实施计划，未纳入 Git
│   └── db/                          # 人工执行的建表/变更脚本，应用启动不执行
├── assets/                          # README 界面预览截图
└── sdk-integration.md               # SDK 用法与 HTTP 直调对接指南
```

## 环境要求

- JDK 17 及以上（`maven.compiler.release=17`；SDK 模块为 8）
- Maven 3.8+
- MySQL 8.0
- Redis 7
- Node.js 20+（管理端构建）
- Docker（仅集成测试使用 Testcontainers，运行应用本身不需要）

> **Windows 终端编码**：项目文件均为 UTF-8，终端需使用 65001 代码页（cmd 中先执行 `chcp 65001`），否则应用日志与 MySQL 客户端中文会显示乱码。VSCode 集成终端已通过本地 `.vscode/settings.json` 自动切换；Maven 构建输出由 `sms-platform-parent/.mvn/jvm.config` 统一为 UTF-8。

## 快速开始

### 后端启动

```bash
# 1. 初始化数据库：按版本号顺序导入 sms 库，已执行过的脚本不要重复执行
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V1__init.sql
# 2. V2：拓宽 app_key 字段
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V2__widen_app_key.sql
# 3. V3：设计对齐变更
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V3__spec_alignment.sql
# 4. V4：补齐表与字段注释
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V4__comments.sql
# 5. V5：修正黑名单两处注释
mysql --default-character-set=utf8mb4 -u root -p sms < docs/db/V5__comment_fix.sql
```

默认配置可直接启动（数据库 root/123456、内置开发主密钥、管理员 admin/Admin@123456）。非默认环境先生成主密钥，再用环境变量覆盖，见 [配置说明](#配置说明)：

```bash
# 生成 AES-256 主密钥（32 字节 base64），用于设置 SMS_MASTER_KEY
openssl rand -base64 32
```

```bash
# 1. 进入 Maven 聚合根，打包全部模块，server 产物在 sms-platform-server/target/
cd sms-platform-parent
mvn -DskipTests package
# 2. 启动后端，默认端口 8089
java -jar sms-platform-server/target/sms-platform-server-0.1.0-SNAPSHOT.jar
# 3. 健康检查：返回 {"status":"UP"} 即启动成功
curl http://localhost:8089/actuator/health
```

首次启动且 `sys_user` 表为空时，会用 `SMS_ADMIN_INIT_USERNAME` / `SMS_ADMIN_INIT_PASSWORD`（默认 `admin` / `Admin@123456`）创建管理员；生产环境务必通过环境变量覆盖初始密码。开发时也可在 IDE 里启动 `.vscode/launch.json` 的 `SmsPlatformApplication`（`projectName` 为 `sms-platform-server`，无需先打包）。

### 管理后台

```bash
# 1. 进入管理端目录
cd sms-platform-admin
# 2. 安装依赖（按 package-lock.json 锁定版本）
npm install
# 3. 启动开发服务器，浏览器访问 http://localhost:5173
npm run dev
# 4. 编译生产包到 dist/，由 Nginx 托管
npm run build
```

`/admin` 与 `/openapi` 请求在开发模式下代理到 `http://localhost:8089`，后端端口不一致时修改 `sms-platform-admin/vite.config.ts` 的 `proxy`。

### Java SDK（可选）

```bash
# 1. 进入 Maven 聚合根
cd sms-platform-parent
# 2. 安装 sms-platform-client 到本地仓库（Java 8 编译），供业务系统引用
mvn -pl :sms-platform-client install
```

用法与对接示例见 [SDK 与对接指南](sdk-integration.md)。

## 配置说明

| 配置项 | 说明 | 默认值 |
| ---- | ---- | ---- |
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

后端打包与启动：

```bash
# 1. 在 Maven 聚合根打包全部模块
cd sms-platform-parent
mvn -DskipTests package
# 2. 回到仓库根，启动 server，默认端口 8089
cd ..
java -jar sms-platform-parent/sms-platform-server/target/sms-platform-server-0.1.0-SNAPSHOT.jar
```

管理端执行 `npm run build` 后，把 `sms-platform-admin/dist/` 交给 Nginx 托管，`/admin` 与 `/openapi` 反向代理到后端 `http://localhost:8089`。

多实例部署时共用同一个 MySQL 与 Redis；ShedLock 依赖数据库表 `shedlock` 保证定时任务单实例执行。日志同时输出到控制台和启动目录下的 `logs/app.log`，按大小与时间滚动归档。

## 常见问题

**Q: `mvn test` 时集成测试因连不上 Docker 而失败？**
A: 集成测试用 Testcontainers 启动 MySQL/Redis，需要本机 Docker 可用；默认 `mvn test` 会跳过 `integration` 组，只跑单元测试。

**Q: 管理端接口 404？**
A: 开发代理默认指向 `http://localhost:8089`，后端端口不一致时修改 `sms-platform-admin/vite.config.ts` 的 `proxy`。

**Q: 启动时报 `sms.crypto.master-key must be 32 bytes base64`？**
A: 用 `openssl rand -base64 32` 重新生成并设置 `SMS_MASTER_KEY`，不要使用明文短语。
