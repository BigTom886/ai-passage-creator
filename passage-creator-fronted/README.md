# passage-creator-fronted

AI 段落创作平台前端（Vue 3 + TypeScript + Vite + Ant Design Vue + Pinia）。

配套后端为仓库中的 [ai-passage-creator](../ai-passage-creator)（Spring Boot 3.5 + MyBatis-Flex + Knife4j）。

## 环境要求

- Node.js `^22.18.0 || >=24.12.0`
- 后端服务运行在 `http://localhost:8567/api`（端口与 context-path 在后端 `application.yml` 中配置）

## 快速开始

```sh
npm install
npm run dev
```

其他命令：

| 命令 | 说明 |
| --- | --- |
| `npm run dev` | 启动开发服务器 |
| `npm run build` | 类型检查 + 生产构建 |
| `npm run build-only` | 仅构建 |
| `npm run type-check` | 仅类型检查（vue-tsc） |
| `npm run openapi2ts` | 从后端 `/api/v3/api-docs` 拉取接口定义，生成 `src/api/` 下的 TypeScript service |

## 目录结构

```
src/
├── api/              # openapi2ts 自动生成的接口代码（勿手工修改）
│   ├── index.ts
│   ├── typings.d.ts
│   └── healthController.ts
├── service/          # 手写接口封装，调用后端 user / passage 接口
│   ├── http.ts       # axios 实例引用 + 统一响应解包
│   ├── user.ts
│   └── passage.ts
├── types/            # 业务类型定义
├── stores/           # pinia 状态（登录态）
├── router/           # 路由表与登录守卫
├── layouts/          # BasicLayout
├── components/       # GlobalHeader / GlobalFooter
├── pages/            # 页面
│   ├── HomePage.vue
│   ├── user/         # 登录、注册
│   ├── admin/        # 用户管理
│   └── passage/      # AI 创作列表、编辑
├── request.ts        # axios 实例与全局响应拦截器
└── App.vue           # ConfigProvider（中文）+ router-view
```

## 后端接口

前端调用的接口契约见 [docs/API.md](docs/API.md)。目前后端仅实现了 `/health/`，
`user` 与 `passage` 模块需要后端补齐后才能真正联调；在此之前页面会正常渲染并给出错误提示。

后端接口实现后，执行 `npm run openapi2ts` 可把接口同步进 `src/api/`。
