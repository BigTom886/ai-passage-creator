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

/** 人工确认正文（可修改），随后生成配图并完成 POST /article/${param0}/content/confirm */
export async function confirmContent(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.confirmContentParams,
  body: API.ContentConfirmRequest,
  options?: { [key: string]: any }
) {
  const { taskId: param0, ...queryParams } = params;
  return request<API.BaseResponseArticleVO>(
    `/article/${param0}/content/confirm`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      params: { ...queryParams },
      data: body,
      ...(options || {}),
    }
  );
}

/** 导出文章 PDF（先出下载条目，再渲染） 响应头先提交，浏览器立刻出现下载条目；普通用户只能导出自己的文章 GET /article/${param0}/export/pdf */
export async function exportPdf(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.exportPdfParams,
  options?: { [key: string]: any }
) {
  const { taskId: param0, ...queryParams } = params;
  return request<any>(`/article/${param0}/export/pdf`, {
    method: "GET",
    params: { ...queryParams },
    ...(options || {}),
  });
}

/** 查看完整文章（按需合成 Markdown） 封面在最前，配图插入对应章节末尾；生成流水线不再提前合成 GET /article/${param0}/full */
export async function getFullArticle(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.getFullArticleParams,
  options?: { [key: string]: any }
) {
  const { taskId: param0, ...queryParams } = params;
  return request<API.BaseResponseArticleFullVO>(`/article/${param0}/full`, {
    method: "GET",
    params: { ...queryParams },
    ...(options || {}),
  });
}

/** 人工确认大纲（可修改），随后生成正文 POST /article/${param0}/outline/confirm */
export async function confirmOutline(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.confirmOutlineParams,
  body: API.OutlineConfirmRequest,
  options?: { [key: string]: any }
) {
  const { taskId: param0, ...queryParams } = params;
  return request<API.BaseResponseArticleVO>(
    `/article/${param0}/outline/confirm`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      params: { ...queryParams },
      data: body,
      ...(options || {}),
    }
  );
}

/** 人工确认标题（可修改），随后生成大纲 POST /article/${param0}/title/confirm */
export async function confirmTitle(
  // 叠加生成的Param类型 (非body参数swagger默认没有生成对象)
  params: API.confirmTitleParams,
  body: API.TitleConfirmRequest,
  options?: { [key: string]: any }
) {
  const { taskId: param0, ...queryParams } = params;
  return request<API.BaseResponseArticleVO>(
    `/article/${param0}/title/confirm`,
    {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
      },
      params: { ...queryParams },
      data: body,
      ...(options || {}),
    }
  );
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

/** 生成文章（异步） style 可选，缺省使用教育风格；imageSources 为逗号分隔的配图方式，缺省表示不限制 POST /article/generate */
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

/** 分页查询文章列表（VO） 普通用户只能查到自己的文章；管理员可按 userId / status 筛选；searchKey 同时对 topic 和 mainTitle 做模糊匹配 POST /article/list/page/vo */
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

/** 获取可选的文章风格 GET /article/styles */
export async function listStyles(options?: { [key: string]: any }) {
  return request<API.BaseResponseListMapStringString>("/article/styles", {
    method: "GET",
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
