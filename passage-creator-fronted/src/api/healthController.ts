// @ts-ignore
/* eslint-disable */
import request from "@/request";

/** 健康检查 检查后端服务是否可用 GET /health/ */
export async function healthCheck(options?: { [key: string]: any }) {
  return request<API.BaseResponseString>("/health/", {
    method: "GET",
    ...(options || {}),
  });
}
