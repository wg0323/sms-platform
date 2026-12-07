# 短信平台 SDK 与对接指南

> 面向接入方业务服务：在现有项目里用 SDK 或 HTTP 直调短信平台，覆盖不带人机校验的纯发送、带人机校验的发码、托管验证码三种用法。读完应能独立完成接入与联调。

## 1. 接入前提与边界

- 调用方是业务服务端（内网 HTTP），浏览器不直连平台；人机校验组件例外，但也要经业务 BFF 代理出网。
- 平台按应用隔离：一个应用一对 `appKey` / `appSecret`，模板、配额、频控、启停都挂在应用上。
- 平台只做发送侧防护：人机校验令牌、号码维度频控、黑名单、应用配额。设备指纹与账号风控仍由业务负责。

## 2. 准备工作

1. 管理端「应用」页新建应用，创建弹窗里保存 `appKey` 与 `appSecret`。`appSecret` 只在创建或「重置密钥」时返回一次，丢失只能重置，旧密钥立即失效。
2. 确认应用的「验证码模式」，它决定发码时要不要带人机校验令牌：

   | captchaMode | 对接方式 |
   | --- | --- |
   | `OFF` | 不带令牌，直接发送，见第 4 节 |
   | `REQUIRED` / `OPTIONAL` | 验证码类模板发送必须带有效 `captchaToken`，见第 5 节 |

3. 「模板」页为应用启用模板，记下模板 ID（数字字符串）。模板变量用 `{name}` 占位，发送时 `params` 必须覆盖全部变量，缺一个返回 `40402`；验证码类模板正文需要包含 `{code}`。
4. 平台内网地址形如 `http://10.0.0.5:8089`，业务服务器需网络可达。

## 3. 引入 SDK（Java 项目）

SDK 模块 `sms-platform-client` 以 Java 8 字节码编译，依赖 Apache HttpClient 4.5 与 Jackson，JDK 8/17 的业务工程都能直接引用。

```xml
<dependency>
  <groupId>com.company.sms</groupId>
  <artifactId>sms-platform-client</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```

尚未发布到公司 Maven 私服时，先在平台仓库执行 `mvn -pl sms-platform-client install` 安装到本地仓库。

`SmsClient` 内部复用连接池，做成单例即可，进程退出时关闭：

```java
import com.company.sms.client.SmsClient;
import com.company.sms.client.SmsClientConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SmsConfig {

    @Bean(destroyMethod = "close")
    public SmsClient smsClient(@Value("${sms.base-url}") String baseUrl,
                               @Value("${sms.app-key}") String appKey,
                               @Value("${sms.app-secret}") String appSecret) {
        return new SmsClient(new SmsClientConfig(baseUrl, appKey, appSecret));
    }
}
```

SDK 覆盖的 4 个方法：

| 方法 | 对应接口 | 返回值 |
| --- | --- | --- |
| `send` | `POST /openapi/v1/sms/send` | `SendSmsResponse(messageId, status)` |
| `sendBatch` | `POST /openapi/v1/sms/batch` | `batchId` |
| `verifyCodeSend` | `POST /openapi/v1/verify-code/send` | `messageId` |
| `verifyCodeVerify` | `POST /openapi/v1/verify-code/verify` | `boolean` |

几个约定：

- 签名头、`Idempotency-Key`、`Content-Digest` 由 SDK 自动生成，业务不用手写；`requestId` 由业务传入，同一次操作的重试必须复用同一个。
- 业务错误统一抛 `SmsApiException`，`getCode()` 为平台错误码（见第 8 节）；网络或解析异常 code 为 `-1`。
- SDK 不做自动重试；连接超时固定 3 秒、读超时固定 5 秒。网络异常时用同一个 `requestId` 重试即可，平台幂等保证不会重复下发。
- 状态查询、批次查询、验证码挑战三个接口 SDK 未封装，需要按第 6 节直调。
- `baseUrl` 填平台根地址（如 `http://10.0.0.5:8089`），不要带 `/openapi` 前缀，SDK 会自行拼接路径。

## 4. 不带人机校验的接入（captchaMode=OFF）

### 4.1 单条发送

```java
import com.company.sms.client.model.SendSmsRequest;
import com.company.sms.client.model.SendSmsResponse;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

Map<String, String> params = new HashMap<String, String>();
params.put("orderNo", "SO20261129001");

SendSmsRequest req = new SendSmsRequest(
    UUID.randomUUID().toString(),   // requestId：幂等键，重试必须复用
    "13800001234",                  // 手机号
    "1",                            // 模板 ID
    params,                         // 模板变量
    "order-notify",                 // scene：频控场景，建议按业务语义固定
    null);                          // captchaToken：未启用传 null

SendSmsResponse resp = client.send(req);
// resp.messageId 如 M20261129001；resp.status 受理成功时为 ACCEPTED
```

- 返回 `ACCEPTED` 表示厂商已受理，终态（`SUCCESS` / `FAILED`）需要通过第 6.4 节查询或回执获取。
- 同一手机号 + scene 的验证码类发送 60 秒内只能发一次，重复返回 `42901`。

### 4.2 批量发送

```java
import com.company.sms.client.model.BatchTarget;
import com.company.sms.client.model.SendBatchRequest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

List<BatchTarget> targets = new ArrayList<BatchTarget>();
targets.add(new BatchTarget("13800001234", new HashMap<String, String>()));
targets.add(new BatchTarget("13900005678", new HashMap<String, String>()));

String batchId = client.sendBatch(new SendBatchRequest(UUID.randomUUID().toString(), "1", targets));
```

- 只支持通知 / 营销模板，验证码模板批量提交返回 `40005`；单批最多 5000 个号码。
- 创建时逐号码预检（号码格式、黑名单、频控），不通过的明细记为 `REJECTED`，不计发送量；频控命中项因计数先自增仍会占用当日额度，通过的进入异步派发。
- 营销模板在 08:00–21:00 窗口外提交，批次状态为 `WAITING`，窗口开启后自动开始，不支持指定发送时间。
- 批次进度与明细用 `GET /openapi/v1/sms/batches/{batchId}` 查询（第 6.4 节，SDK 未封装）。

### 4.3 托管验证码（平台负责生成、存储、校验）

```java
import com.company.sms.client.model.VerifyCodeSendRequest;
import com.company.sms.client.model.VerifyCodeVerifyRequest;

// 发码：code 由平台生成并填入模板的 {code}
String messageId = client.verifyCodeSend(new VerifyCodeSendRequest(
    UUID.randomUUID().toString(), "13800001234", "1", "login", null));

// 校验：用户输入后
try {
    boolean ok = client.verifyCodeVerify(new VerifyCodeVerifyRequest("13800001234", "login", "123456"));
} catch (com.company.sms.client.SmsApiException e) {
    // e.getCode(): 42101 验证码错误 / 42102 已过期 / 42103 失败次数超限
}
```

- 托管验证码只能使用验证码类（VERIFY）模板，否则返回 `40401`；`scene` 必填，并与后续校验保持一致。
- 规则：6 位数字、有效期 5 分钟、失败 5 次作废、同号码同场景 60 秒内不可重发（`42901`）。
- 校验失败时平台返回业务码 `42101` / `42102` / `42103`，SDK 会抛 `SmsApiException` 而不是返回 `false`；`false` 分支实际只在 `code=0` 且 `ok=false` 时出现，不要只判断布尔值。

## 5. 带人机校验的接入（captchaMode=REQUIRED / OPTIONAL）

### 5.1 服务端语义

- `REQUIRED` 与 `OPTIONAL` 在服务端行为一致，差别只在管理端提示文案：验证码类模板发送必须携带有效 `captchaToken`，缺失、过期、已用、scene 不匹配都返回 `42302`。
- 通知 / 营销类发送可以不携带；一旦携带，同样核销校验，无效返回 `42302`。
- 令牌一次性，绑定「应用 + 手机号 + scene」，有效期 120 秒；校验通过后只能发一个号码的一条短信。

### 5.2 完整流程

```mermaid
sequenceDiagram
    participant U as 用户浏览器
    participant B as 业务服务端（BFF）
    participant P as 短信平台

    U->>B: 打开发码页面
    B->>P: POST /openapi/v1/captcha/get（签名直调）
    P-->>B: data: {repCode, repMsg, repData}
    B-->>U: 透传 AJ-Captcha 组件渲染挑战
    U->>B: 完成滑动/点选，提交 captchaVerification
    B->>P: POST /openapi/v1/captcha/check {captchaVerification, phone, scene}
    P-->>B: data: {captchaToken, expiresIn: 120}
    B->>P: SDK send / verifyCodeSend，携带 captchaToken 与相同 scene
    P-->>B: messageId（令牌已核销）
```

### 5.3 BFF 直调 captcha 接口

SDK 未封装 `/captcha/get` 与 `/captcha/check`，业务 BFF 用同一套签名直调。`ClientSigner` 是 SDK 的公开类，可直接复用：

```java
import com.company.sms.client.ClientSigner;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class SignedPost {

    private static final CloseableHttpClient HTTP = HttpClients.createDefault();

    private SignedPost() {
    }

    public static String post(String baseUrl, String appKey, String appSecret,
                              String path, String bodyJson) throws Exception {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString();
        String sign = ClientSigner.sign(appSecret, appKey, timestamp, nonce,
            bodyJson.getBytes(StandardCharsets.UTF_8));
        HttpPost post = new HttpPost(baseUrl + path);
        post.setHeader("X-App-Key", appKey);
        post.setHeader("X-Timestamp", timestamp);
        post.setHeader("X-Nonce", nonce);
        post.setHeader("X-Sign", sign);
        post.setEntity(new StringEntity(bodyJson, StandardCharsets.UTF_8));
        try (CloseableHttpResponse resp = HTTP.execute(post)) {
            return EntityUtils.toString(resp.getEntity(), StandardCharsets.UTF_8);
        }
    }
}
```

调用示例（真实代码请用 Jackson 拼 JSON）：

```java
// 1) 取挑战：把返回的 data 原样透传给前端 AJ-Captcha 组件
String challenge = SignedPost.post(base, appKey, appSecret,
    "/openapi/v1/captcha/get", "{\"captchaType\":\"blockPuzzle\"}");

// 2) 校验并换令牌：captchaVerification 为前端组件回调值
String checked = SignedPost.post(base, appKey, appSecret, "/openapi/v1/captcha/check",
    "{\"captchaType\":\"blockPuzzle\",\"captchaVerification\":\"" + captchaVerification
        + "\",\"phone\":\"13800001234\",\"scene\":\"login\"}");
// 返回 {"code":0,"message":"ok","data":{"captchaToken":"...","expiresIn":120}}
```

### 5.4 携带令牌发码

```java
// 纯发送：scene 必须与换取令牌时一致
SendSmsRequest req = new SendSmsRequest(requestId, phone, templateId, params, "login", captchaToken);

// 托管验证码
String messageId = client.verifyCodeSend(
    new VerifyCodeSendRequest(requestId, phone, templateId, "login", captchaToken));
```

- 纯发送接口的 `scene` 缺省会用 `templateId`，与令牌绑定的 scene 对不上就会 `42302`，带令牌时务必显式传。
- 同 `requestId` 重试会先命中幂等记录、直接返回首次结果，不会重复核销令牌。

### 5.5 前端组件

- 使用 AJ-Captcha 官方提供的 Vue / uni-app / 小程序 / App 组件，验证码类型默认 `blockPuzzle`（拼图），平台也支持 `clickWord`（点选）。
- 组件只与业务 BFF 交互，不直连平台；BFF 把 `/captcha/get` 返回的 `data`（`{repCode, repMsg, repData}`）原样透传即可渲染。
- 组件校验通过后的 `captchaVerification` 字符串原样交给 BFF 调 `/captcha/check`。

### 5.6 带令牌时的常见失败

| 返回码 | 常见原因 |
| --- | --- |
| `42301` | 用户未完成校验或轨迹校验未通过，重新拉取挑战即可 |
| `42302` | scene 与换令牌时不一致；令牌超过 120 秒；同一令牌第二次使用 |

## 6. HTTP 直调（非 Java 项目或排障）

所有接口前缀 `/openapi/v1/`，请求和响应都是 UTF-8 JSON。业务错误 HTTP 状态通常仍为 200，以响应体 `code` 判断；幂等拦截是例外（缺 `Idempotency-Key` 返回 400，处理中 409，同 key 不同请求 422）。

### 6.1 必带请求头

| 请求头 | 说明 |
| --- | --- |
| `X-App-Key` | 应用 Key |
| `X-Timestamp` | 当前毫秒时间戳，与平台时间偏差超过 ±5 分钟返回 `40002` |
| `X-Nonce` | 随机 UUID，平台 10 分钟内去重，重复返回 `40001` |
| `X-Sign` | 见 6.2 |
| `Idempotency-Key` | 8~128 位 `[A-Za-z0-9_-]`，仅 `/sms/send` 与 `/sms/batch` 强制 |
| `Content-Digest` | `sha-256=:<base64>:`，有 body 的幂等接口必带，按实际发送字节计算 |

### 6.2 签名算法

```text
X-Sign = hex(HMAC-SHA256(appSecret, appKey + "\n" + timestamp + "\n" + nonce + "\n" + hex(SHA-256(rawBody))))
```

- `rawBody` 用实际发送的 UTF-8 字节；GET 请求 body 为空，按空串计算（SHA-256 为空串的十六进制为 `e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855`）。
- 先算 body 的 SHA-256 十六进制小写字符串，再拼 4 行内容做 HMAC，输出十六进制小写，大小写不敏感。

### 6.3 幂等约定

- `Idempotency-Key`：同一操作的所有重试必须复用；相同 key 正在处理中返回 409，同 key 不同请求体返回 422，完成后 24 小时内重放首次响应。
- 业务 `requestId`：24 小时内重复提交返回首次结果；同 `requestId` 但手机号 / 模板 / 参数不一致返回 `40901`。

### 6.4 状态与批次查询

```http
GET /openapi/v1/sms/records/{messageId}
GET /openapi/v1/sms/batches/{batchId}?page=1&size=20
```

两个接口同样需要签名，GET body 为空。单条查询返回 `{messageId, status}`；批次查询返回批次汇总 `{batchId, status, totalCount, acceptedCount, rejectedCount}` 与分页明细 `{list, total}`，明细字段为 `messageId / phoneMask / status / errorCode / createdAt`。

状态取值：

| 状态 | 含义 |
| --- | --- |
| `PENDING` | 已落库，待派发 |
| `SENDING` | 批量 Worker 正在发送（内部工作态） |
| `ACCEPTED` | 厂商已受理，等待终态回执 |
| `SUCCESS` / `FAILED` | 终态 |
| `EXPIRED` | 超时未拿到回执，补偿任务标记为未知 |
| `REJECTED` | 批量预检拦截，仅出现在批次明细 |

## 7. 回执获取（当前版本）

- 平台到业务的回调代码已就绪：按记录的终态逐条回调 `callbackUrl`（失败按 1m / 5m / 30m / 2h 重试 4 次），批次完成时回调汇总（只尝试一次，失败不重试），请求头带 `X-Sms-Timestamp` 与 `X-Sms-Sign`。
- 但应用管理端目前没有 `callbackSecret` 的录入入口，回执任务检测不到密钥会直接跳过，所以一期即使配了 `callbackUrl` 也不会收到投递。
- 接入方当前以第 6.4 节查询接口为准：单条轮询 `records`，批量轮询 `batches`。回调报文与签名规则等入口补齐后以 [设计文档](docs/superpowers/specs/2026-11-28-sms-platform-design.md) 的 5.4 节为准。

## 8. 错误码与排查

| 返回码 | 含义 | 处理建议 |
| --- | --- | --- |
| `0` | 成功 | — |
| `40001` | 签名无效 | 检查签名拼接顺序与 body 字节 |
| `40002` | 时间戳过期 | 校正业务服务器时钟 |
| `40003` | 应用不存在或已禁用 | 管理端确认应用状态 |
| `40004` | 来源 IP 不在白名单 | 应用的 IP 白名单只填业务服务器出口 IP |
| `40005` | 参数校验失败 | 检查必填字段；验证码模板不能批量提交 |
| `40301` | 号码在黑名单 | 风控拉黑或营销退订，换号前先确认名单 |
| `40401` | 模板不存在 / 未启用 / 不属于该应用 | 管理端确认模板已启用且属于当前应用 |
| `40402` | 模板变量缺失或非法 | `params` 覆盖模板内全部 `{name}` |
| `40901` | 幂等冲突 | 同 `requestId` 换了参数，新的业务操作请生成新 `requestId` |
| `42101` / `42102` / `42103` | 验证码错误 / 过期 / 失败超限 | 失败超限后必须重新发码 |
| `42301` | 人机校验未通过 | 重新拉取挑战 |
| `42302` | 发送令牌无效或过期 | 检查 scene 一致性、120 秒有效期、是否已核销 |
| `42901` | 号码频控（发送间隔） | 验证码类同号码同场景 60 秒间隔 |
| `42902` | 号码日上限 | 验证码类单应用 10 条/日、全平台 15 条/日 |
| `42903` | 应用日配额用尽 | 次日恢复，或管理端调整配额 |
| `42904` | 全平台限频 | 稍后重试 |
| `42905` | 应用 QPS 超限 | 降速，按应用配置的 QPS 上限（新建时默认 50 次/秒） |
| `50001` | 通道超时 / 不可用 | 平台已尝试备用通道，稍后重试 |
| `50002` | 厂商余额不足 | 联系平台运营 |
| `50003` | 平台内部错误 | 带 `messageId` 与时间点联系平台 |

排查顺序建议：先看 `code` 定位是鉴权、频控还是通道问题；带 `requestId` / `messageId` 与平台日志核对。联调阶段高频踩坑：

- 联调重发总是 `42901`：验证码类同号码 60 秒内只能发一次，换号或等待。
- 带令牌一直 `42302`：`scene` 与换取令牌时不一致，或复用了已核销的令牌。
- 重试报 `40901`：重试复用了 `requestId` 但改了参数；幂等重试必须原样重发。

## 9. 接入验证（测试）

`sms-platform-server` 的 [SdkFlowE2ETest](sms-platform-parent/sms-platform-server/src/test/java/com/company/sms/e2e/SdkFlowE2ETest.java) 用真实 `SmsClient` 调真实平台实例（Testcontainers 启动 MySQL 8 与 Redis 7，WireMock 模拟厂商通道），覆盖本指南的两种接入方式：

| 用例 | 验证内容 |
| --- | --- |
| `sdkSendWithoutCaptchaIsAcceptedAndIdempotent` | 单条发送返回 `ACCEPTED`；同 `requestId` 重试返回同一 `messageId`，厂商只收到一次下发 |
| `sdkBatchWithoutCaptchaIsDispatchedToAllTargets` | 批量创建经 Worker 派发，明细全部 `ACCEPTED`，批次 `FINISHED` |
| `sdkOtpWithoutCaptchaSendsAndVerifies` | 托管发码返回 `messageId`；校验成功；错误码抛 `42101` |
| `sdkSendWithCaptchaTokenIssuesConsumesAndRejectsReuse` | 无令牌 `42302`；换令牌后发送成功；令牌复用、scene 不一致均 `42302`；带令牌托管发码成功 |

运行前需本机 Docker 可用；仓库默认跳过测试，需显式覆盖：

```bash
cd sms-platform-parent
mvn -pl sms-platform-server -am test -Dmaven.test.skip=false -Dtest=SdkFlowE2ETest -Dtest.excluded.groups=disabled -Dsurefire.failIfNoSpecifiedTests=false
```

- AJ-Captcha 的滑动轨迹无法自动化，测试里 `CaptchaFacade.check` 被桩为通过；`/captcha/check` 的签名、令牌签发与绑定、发送时核销全部走真实代码与真实 HTTP。
- 测试结束日志里的 `CannotCreateTransactionException` 属关闭噪声：Testcontainers 先停 MySQL，调度线程仍在轮询，不影响用例结果。
