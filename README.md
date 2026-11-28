# AI 文章创作器（ai-passage-creator）

一个前后端分离的 AI 文章创作平台：采用 **Human-in-the-loop（人机协同）** 的四阶段流水线，把「标题 → 大纲 → 正文 → 配图」拆成四步，每一步生成后暂停，等用户修改确认再继续。生成过程通过 SSE 实时推送，支持多种配图方式、会员支付、免费额度控制、PDF 导出与管理端数据统计。

- 后端：Spring Boot 3.5 + Java 21 + MyBatis-Flex + MySQL + Redis
- 前端：Vue 3 + TypeScript + Vite + Ant Design Vue + Pinia + ECharts
- 模型：任意 OpenAI 兼容接口（默认 DeepSeek，可换成星火、LiteLLM 等）

---

## 核心特性

| 模块 | 能力 |
| --- | --- |
| 人机协同创作 | 标题、大纲、正文、配图四阶段，每阶段可编辑后确认；阶段间用 SSE 推送进度 |
| 文章风格 | 科技 / 情感 / 教育 / 轻松幽默 四种风格，提示词内置 |
| 配图方式 | Pexels 图库、Mermaid 流程图、Iconify 图标、表情包检索、SVG 概念图；Picsum 作为系统降级方案 |
| 用户体系 | 注册 / 登录 / 退出，Session + Redis 持久化，角色 `user` / `admin` / `vip` |
| 免费额度 | 非会员每天 10 篇；会员与管理员不限次数；表情包、SVG 为会员专享 |
| 会员支付 | Stripe Checkout 一次性购买永久会员（$199），Webhook 异步开通，支持退款与支付记录 |
| 作品管理 | 分页列表、关键词搜索、详情、完整图文、Markdown / PDF 导出 |
| 管理后台 | 用户管理、创作量 / 成功率 / 用户活跃度统计（ECharts 可视化） |
| 可观测性 | OpenTelemetry → Langfuse，按任务追踪每次模型调用 |

---

## 技术栈

### 后端

| 组件 | 版本 / 说明 |
| --- | --- |
| Java | 21 |
| Spring Boot | 3.5.10 |
| MyBatis-Flex | 1.11.1（`camelToUnderline = false`，字段名与表列名一致） |
| MySQL | 8.x |
| Redis | Spring Session 存储登录态 |
| LangChain4j | 1.23.0，OpenAI 兼容协议，流式 + 非流式两套模型 |
| Stripe Java SDK | 31.2.0 |
| 文档 | Knife4j 4.4.0 / springdoc OpenAPI 3 |
| PDF | openhtmltopdf + commonmark（Markdown → HTML → PDF） |
| 观测 | micrometer-tracing-bridge-otel + OTLP exporter |

### 前端

| 组件 | 版本 / 说明 |
| --- | --- |
| Vue | 3.5（`<script setup>`） |
| TypeScript | 6.x，严格模式 |
| Vite | 8.x |
| Ant Design Vue | 4.2 |
| Pinia / Vue Router | 3.x / 4.x |
| ECharts | 6.x（按需引入，仅管理端统计页加载） |
| lossless-json | 解析雪花 ID，避免 18~19 位 Long 精度丢失 |
| markdown-it | 正文渲染 |

---

## 系统架构

```
┌──────────────────────────────┐
│  Vue 3 SPA (Vite, :5173)     │
│  创作流程 / 会员 / 管理后台  │
└──────────────┬───────────────┘
               │ REST + SSE (Cookie Session)
┌──────────────▼───────────────┐
│  Spring Boot (:8567, /api)   │
│  Controller → Service        │
│  ├─ ArticlePipelineService   │ 四阶段流水线（线程池异步）
│  ├─ LangChain4j Agents       │ 标题 / 大纲 / 正文 / 配图
│  ├─ ImageServiceStrategy     │ 多配图方式 + 自动降级
│  ├─ PaymentService           │ Stripe Checkout / Webhook / 退款
│  └─ StatsService             │ 管理端聚合统计
└───┬────────┬────────┬────────┘
    │        │        │
┌───▼───┐ ┌──▼───┐ ┌──▼──────────────────────────┐
│ MySQL │ │Redis │ │ 外部服务                     │
└───────┘ └──────┘ │ LLM / Pexels / Iconify / Bing│
                   │ 腾讯云 COS / Stripe / Langfuse│
                   └─────────────────────────────┘
```

### 创作流水线

```
POST /api/article/generate
   │  校验登录、每日配额、配图权限 → 落库（phase=CREATED）
   ▼
[1] 生成标题 ──SSE──▶ WAIT_TITLE
   │  POST /api/article/{taskId}/title/confirm   （可修改标题）
   ▼
[2] 生成大纲 ──SSE──▶ WAIT_OUTLINE
   │  POST /api/article/{taskId}/outline/confirm （可修改大纲）
   ▼
[3] 生成正文 ──SSE──▶ WAIT_CONTENT
   │  POST /api/article/{taskId}/content/confirm （可修改正文）
   ▼
[4] 分析配图需求 → 逐张生成 → 上传 COS ──SSE──▶ COMPLETED
```

前端通过 `GET /api/article/stream/{taskId}` 订阅事件流；每个阶段结束后服务端发送 `STAGE_DONE` 并关闭连接，用户确认后重新订阅下一阶段。

---

## 目录结构

```
ai-passage-creator/
├── ai-passage-creator/                 # Spring Boot 后端
│   ├── src/main/java/com/wc/ai_passage_creator/
│   │   ├── agent/                      # 智能体与四阶段流水线
│   │   ├── aop/                        # @AuthCheck 角色校验
│   │   ├── common/                     # 统一响应、分页、删除请求
│   │   ├── config/                     # CORS、Stripe、COS、可观测性、故障恢复
│   │   ├── constant/                   # 配额、SSE、角色等常量
│   │   ├── controller/                 # REST 接口
│   │   ├── exception/                  # 业务异常与错误码
│   │   ├── mapper/                     # MyBatis-Flex Mapper
│   │   ├── model/                      # entity / dto / vo / enums
│   │   └── service/                    # 业务逻辑与外部服务封装
│   ├── src/main/resources/
│   │   ├── prompt/                     # 四个智能体的提示词
│   │   ├── sql/                        # 建表与会员迁移脚本
│   │   └── application.yml             # 公共配置（密钥用环境变量占位）
│   └── pom.xml
├── passage-creator-fronted/            # Vue 3 前端
│   ├── src/
│   │   ├── api/                        # openapi2ts 自动生成代码
│   │   ├── components/                 # 页头、页脚、文章预览等
│   │   ├── composables/                # SSE 流式订阅
│   │   ├── constants/                  # 风格、配图、支付文案
│   │   ├── layouts/                    # 基础布局
│   │   ├── pages/                      # 创作 / 会员 / 管理 / 登录注册
│   │   ├── router/                     # 路由与登录守卫
│   │   ├── service/                    # 手写接口封装
│   │   ├── stores/                     # Pinia 登录态
│   │   ├── types/                      # 业务类型
│   │   ├── request.ts                  # axios 实例（无损 JSON 解析）
│   │   └── main.ts
│   ├── vite.config.ts
│   └── package.json
└── README.md
```

---

## 快速开始

### 环境要求

- JDK 21
- MySQL 8.x
- Redis 6+
- Node.js `^22.18.0 || >=24.12.0`
- Maven 3.10（仓库自带 `mvnw`，无需单独安装）

### 1. 初始化数据库

```bash
mysql -u root -p < ai-passage-creator/src/main/resources/sql/create_table.sql
mysql -u root -p < ai-passage-creator/src/main/resources/sql/add_vip_payment.sql
```

第一条脚本会创建数据库 `ai-passage-creator` 和 `user`、`article` 表；第二条添加会员字段与 `payment_record` 表。

### 2. 启动 Redis

```bash
redis-server
```

默认连接 `localhost:6379`、`database 0`、无密码，可在 `application.yml` 中修改。

### 3. 配置密钥

项目把公共配置放在 `application.yml`，把**密钥和本地连接参数**放在 `application-local.yml`。该文件已被 `.gitignore` 忽略，且由 `spring.config.import` 自动加载（不存在也能启动，但相关功能不可用）。

在 `ai-passage-creator/src/main/resources/` 下新建 `application-local.yml`：

```yaml
langchain4j:
  open-ai:
    chat-model:
      api-key: sk-your-model-key
      base-url: https://api.deepseek.com/v1
      model-name: deepseek-chat
    # 流式模型不会继承上面的配置，需要再写一份
    streaming-chat-model:
      api-key: sk-your-model-key
      base-url: https://api.deepseek.com/v1
      model-name: deepseek-chat

pexels:
  api-key: your-pexels-api-key

cos:
  client:
    host: https://your-bucket-1250000000.cos.ap-guangzhou.myqcloud.com
    secretId: your-secret-id
    secretKey: your-secret-key
    region: ap-guangzhou
    bucket: your-bucket-1250000000

stripe:
  api-key: sk_test_xxx
  webhook-secret: whsec_xxx
  success-url: http://localhost:5173/vip?success=true
  cancel-url: http://localhost:5173/vip?cancelled=true
```

也可以全部使用环境变量（`application.yml` 已提供占位）：

| 变量 | 必填 | 说明 |
| --- | --- | --- |
| `DEEPSEEK_API_KEY` | 是 | 模型 API Key（任意 OpenAI 兼容服务） |
| `DEEPSEEK_BASE_URL` | 否 | 默认 `https://api.deepseek.com/v1` |
| `DEEPSEEK_MODEL` | 否 | 默认 `deepseek-chat` |
| `PEXELS_API_KEY` | 使用 Pexels 配图时必填 | Pexels 图库检索 |
| `COS_HOST` / `COS_BUCKET` / `COS_REGION` | 是 | 腾讯云 COS 地址信息 |
| `COS_SECRET_ID` / `COS_SECRET_KEY` | 是 | 腾讯云 COS 密钥 |
| `LANGFUSE_AUTH` | 否 | `Basic base64(pk:sk)`，不配则不导出链路 |
| `ARTICLE_PDF_FONT_PATH` | 否 | 中文字体 TTF 路径；Linux 部署建议显式指定 |

> 配图阶段会把所有图片统一上传到 COS，未配置 COS 会导致配图失败或降级。
> MySQL / Redis 连接目前写在 `application.yml`（默认 `root/123456`），部署前请改成自己的账号密码。

### 4. 启动后端

```bash
cd ai-passage-creator
./mvnw spring-boot:run
```

Windows 使用：

```bash
mvnw.cmd spring-boot:run
```

- 服务地址：`http://localhost:8567/api`
- 健康检查：`http://localhost:8567/api/health/`
- 接口文档（Knife4j）：`http://localhost:8567/api/doc.html`
- OpenAPI JSON：`http://localhost:8567/api/v3/api-docs`

### 5. 启动前端

```bash
cd passage-creator-fronted
npm install
npm run dev
```

访问 `http://localhost:5173`。

前端请求地址硬编码在 `passage-creator-fronted/src/request.ts` 的 `baseURL`（`http://localhost:8567/api`），部署到其他环境时记得修改。

### 默认账号

| 账号 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `12345678` | 管理员 |
| `user` | `12345678` | 普通用户 |
| `test` | `12345678` | 普通用户 |

密码使用 MD5 + 盐值存储（`UserServiceImpl.getEncryptPassword`）。**这些只是本地演示账号，部署后请立即修改管理员密码，或删除初始化数据重新注册。**

---

## 会员与额度

- 永久会员定价 **$199**（`ProductTypeEnum.VIP_PERMANENT`），通过 Stripe Checkout 一次性支付，支付成功后角色升级为 `vip`，不设过期时间。
- 免费用户每天最多生成 **10 篇**（`ArticleConstant.FREE_DAILY_ARTICLE_LIMIT`），按当天创建的文章数统计，已软删除的文章同样计入，防止绕过限制。
- 免费用户可选配图方式：`PEXELS`、`MERMAID`、`ICONIFY`。
- 会员 / 管理员：不限次数，且解锁 `EMOJI_PACK`、`SVG_DIAGRAM`。
- `PICSUM` 仅作为系统降级方案，不对用户开放；`NANO_BANANA` 为预留枚举，暂无实现。

### Stripe Webhook（本地开发）

Webhook 路由是 **`POST /api/webhook/stripe`**（注意不是 `/api/payment/webhook`）。

1. 用 cloudflared / ngrok 把本地 `8567` 端口暴露成公网 HTTPS 地址；
2. 在 Stripe Dashboard 添加端点：`https://<你的域名>/api/webhook/stripe`；
3. 订阅事件：`checkout.session.completed`、`checkout.session.async_payment_succeeded`；
4. 把端点生成的 `whsec_...` 填到 `application-local.yml` 的 `stripe.webhook-secret`；
5. 本地支付完成后，前端会员中心会轮询登录用户状态，Webhook 处理成功即刷新为 VIP。

退款会调用 Stripe Refund 并把用户角色恢复为 `user`、清空 `vipTime`。

---

## API 概览

所有接口统一前缀 `/api`，返回结构：

```json
{ "code": 0, "data": {}, "message": "ok" }
```

`code = 0` 表示成功，其余为业务错误码。

### 用户

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/user/register` | 注册 |
| POST | `/user/login` | 登录（写入 Session） |
| GET | `/user/get/login` | 获取当前登录用户 |
| POST | `/user/logout` | 退出登录 |
| POST | `/user/list/page/vo` | 分页查询用户（管理员） |
| POST | `/user/update` | 更新用户（管理员） |
| POST | `/user/delete` | 删除用户（管理员） |

### 文章

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/article/generate` | 发起创作（异步，返回 taskId） |
| GET | `/article/quota` | 查询今日配额 |
| GET | `/article/styles` | 可选文章风格 |
| GET | `/article/stream/{taskId}` | 订阅 SSE 事件流 |
| POST | `/article/{taskId}/title/confirm` | 确认标题 |
| POST | `/article/{taskId}/outline/confirm` | 确认大纲 |
| POST | `/article/{taskId}/content/confirm` | 确认正文 |
| POST | `/article/list/page/vo` | 文章分页列表 |
| GET | `/article/{taskId}` | 文章详情 |
| GET | `/article/{taskId}/full` | 完整图文（按需合成 Markdown） |
| GET | `/article/{taskId}/export/pdf` | 导出 PDF |
| POST | `/article/delete` | 删除文章 |

### 支付 / 统计

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/payment/create-vip-session` | 创建 Stripe Checkout 会话 |
| POST | `/payment/refund` | 会员退款（仅 VIP） |
| GET | `/payment/records` | 当前用户支付记录 |
| POST | `/webhook/stripe` | Stripe Webhook（验签） |
| GET | `/stats/admin` | 管理端统计（仅管理员） |
| GET | `/health/` | 健康检查 |

管理端统计返回：总创作数、今日创作、成功率、总用户数、今日新增 / 活跃用户、近 14 天趋势、状态分布、创作量 Top 10。

---

## 构建与部署

```bash
# 后端
cd ai-passage-creator
./mvnw clean package -DskipTests
java -jar target/ai-passage-creator-0.0.1-SNAPSHOT.jar

# 前端
cd passage-creator-fronted
npm run build
# 产物在 dist/，交给 Nginx 等静态服务器
```

部署注意事项：

- 反向代理需要为 SSE 关闭响应缓冲（Nginx：`proxy_buffering off;`），并把读超时调到 30 分钟以上（后端 SSE 超时为 30 分钟，正文流式生成为 10 分钟）。
- 生产环境需提供公网 HTTPS 地址给 Stripe Webhook，并在 Stripe Dashboard 配置对应事件。
- 前端 `request.ts` 的 `baseURL` 与后端 CORS 目前面向本地开发（允许所有来源 + 携带 Cookie），上线前请收紧。
- Linux 服务器导出 PDF 时需指定中文字体：`ARTICLE_PDF_FONT_PATH=/path/to/font.ttf`，注意只支持 TTF，不支持 TTC 字体集。

---

## 开发说明

- 后端使用 Spring Boot DevTools，修改 `target/classes` 下的资源会触发热重载。
- 前端接口类型可通过 `npm run openapi2ts` 从 `/api/v3/api-docs` 重新生成（需后端已启动）。
- 后端日志默认打印模型请求与响应（`log-requests` / `log-responses`），会包含用户文章内容；对公网部署时建议关闭。
- 各智能体提示词位于 `ai-passage-creator/src/main/resources/prompt/`，可直接调整生成风格。

---

## 许可证

仓库暂未附带 LICENSE 文件，正式开源前请补充合适的开源许可证。
