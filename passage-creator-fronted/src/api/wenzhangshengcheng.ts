// @ts-ignore
/* eslint-disable */
import request from "@/request";

/** 按任务ID查询文章 GET /article/${param0} */
export async function getByTaskId(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.getByTaskIdParams,
  options?: { [key: string]: any }
) {
  const { taskId: param0, ...queryParams } = params;
  return request<API.BaseResponseArticleVO>(`/article/${param0}`, {
    method: "GET",
    params: { ...queryParams },
    ...(options || {}),
  });
}

/** 智能体3：生成正文（临时验证接口） GET /article/content */
export async function content(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.contentParams,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseString>("/article/content", {
    method: "GET",
    params: {
      ...params,
    },
    ...(options || {}),
  });
}

/** 删除文章（普通用户只能删自己的） POST /article/delete */
export async function deleteUsingPost(
  body: API.DeleteRequest,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseBoolean>("/article/delete", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    data: body,
    ...(options || {}),
  });
}

/** 生成文章（异步） POST /article/generate */
export async function generate(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.generateParams,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseString>("/article/generate", {
    method: "POST",
    params: {
      ...params,
    },
    ...(options || {}),
  });
}

/** 智能体4：配图分析（临时验证接口） GET /article/image-plan */
export async function imagePlan(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.imagePlanParams,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseImagePlan>("/article/image-plan", {
    method: "GET",
    params: {
      ...params,
    },
    ...(options || {}),
  });
}

/** 配图链路自测：搜索并返回图片地址 GET /article/image-test */
export async function imageTest(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.imageTestParams,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseString>("/article/image-test", {
    method: "GET",
    params: {
      ...params,
    },
    ...(options || {}),
  });
}

/** 分页查询文章列表（VO） 普通用户只能查到自己的文章；管理员可按 userId / status 筛选 POST /article/list/page/vo */
export async function listArticleVoByPage(
  body: API.ArticleQueryRequest,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponsePageArticleVO>("/article/list/page/vo", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    data: body,
    ...(options || {}),
  });
}

/** 智能体2：生成大纲（临时验证接口） GET /article/outline */
export async function outline(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.outlineParams,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseOutlineResult>("/article/outline", {
    method: "GET",
    params: {
      ...params,
    },
    ...(options || {}),
  });
}

/** 订阅文章生成事件流（SSE） GET /article/stream/${param0} */
export async function stream(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.streamParams,
  options?: { [key: string]: any }
) {
  const { taskId: param0, ...queryParams } = params;
  return request<API.SseEmitter>(`/article/stream/${param0}`, {
    method: "GET",
    params: { ...queryParams },
    ...(options || {}),
  });
}

/** 智能体1：生成标题（临时验证接口） GET /article/title */
export async function title(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.titleParams,
  options?: { [key: string]: any }
) {
  return request<API.BaseResponseTitleResult>("/article/title", {
    method: "GET",
    params: {
      ...params,
    },
    ...(options || {}),
  });
}
