package com.wc.ai_passage_creator.service.impl;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

import com.wc.ai_passage_creator.config.IconifyConfig;
import com.wc.ai_passage_creator.model.dto.ImageData;
import com.wc.ai_passage_creator.model.dto.ImageRequest;
import com.wc.ai_passage_creator.model.enums.ImageMethodEnum;
import com.wc.ai_passage_creator.service.ImageService;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Iconify 图标库检索服务
 * 提供 275k+ 开源图标检索和 SVG 生成
 *
 * @author <a href="https://codefather.cn">编程导航学习圈</a>
 */
@Service
@Slf4j
public class IconifyService implements ImageService {

    private static final String SVG_MIME_TYPE = "image/svg+xml";

    @Resource
    private IconifyConfig iconifyConfig;

    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build();

    @Override
    public ImageData getImageData(ImageRequest request) {
        String keywords = request == null ? null : request.getEffectiveParam(false);
        if (StrUtil.isBlank(keywords)) {
            log.warn("Iconify 搜索关键词为空");
            return null;
        }

        try {
            // 1. 搜索图标
            String searchResult = callApi(buildSearchUrl(keywords.trim()));
            if (StrUtil.isBlank(searchResult)) {
                return null;
            }

            // 2. 解析结果，获取第一个图标
            String iconName = extractFirstIcon(searchResult);
            if (iconName == null) {
                log.warn("Iconify 未检索到图标: {}", keywords);
                return null;
            }

            // 3. 构建 SVG URL
            String svgUrl = buildSvgUrl(iconName);
            if (svgUrl == null) {
                return null;
            }
            log.info("Iconify 图标检索成功: {} -> {}", keywords, iconName);

            return ImageData.builder()
                    .url(svgUrl)
                    .mimeType(SVG_MIME_TYPE)
                    .dataType(ImageData.DataType.URL)
                    .build();
        } catch (Exception e) {
            log.error("Iconify 图标检索异常, keywords={}", keywords, e);
            return null;
        }
    }

    @Override
    public ImageMethodEnum getMethod() {
        return ImageMethodEnum.ICONIFY;
    }

    /**
     * 构建搜索 URL
     */
    private String buildSearchUrl(String keywords) {
        String encodedKeywords = URLEncoder.encode(keywords, StandardCharsets.UTF_8);
        return String.format("%s/search?query=%s&limit=%d",
                getApiBaseUrl(),
                encodedKeywords,
                iconifyConfig.getSearchLimit());
    }

    /**
     * 调用 Iconify API
     */
    private String callApi(String url) {
        try {
            Request request = new Request.Builder().url(url).build();
            try (Response response = httpClient.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    log.error("Iconify API 调用失败: url={}, code={}", url, response.code());
                    return null;
                }
                ResponseBody body = response.body();
                return body == null ? null : body.string();
            }
        } catch (IOException e) {
            log.error("Iconify API 调用异常: url={}", url, e);
            return null;
        }
    }

    /**
     * 从搜索结果中提取第一个图标名称
     */
    private String extractFirstIcon(String jsonResponse) {
        try {
            JSONArray icons = JSONUtil.parseObj(jsonResponse).getJSONArray("icons");
            if (icons == null || icons.isEmpty()) {
                return null;
            }
            String iconName = icons.getStr(0);
            return StrUtil.isBlank(iconName) ? null : iconName.trim();
        } catch (Exception e) {
            log.error("解析 Iconify 搜索结果失败", e);
            return null;
        }
    }

    /**
     * 构建 SVG URL
     *
     * @param iconName 图标名称（格式：prefix:name，如 mdi:home）
     * @return SVG URL，图标名称非法时返回 null
     */
    private String buildSvgUrl(String iconName) {
        if (!iconName.contains(":")) {
            log.warn("Iconify 图标名称格式非法: {}", iconName);
            return null;
        }

        // 将 "mdi:home" 转换为 "mdi/home"
        String path = iconName.replace(":", "/");
        StringBuilder url = new StringBuilder(getApiBaseUrl()).append("/").append(path).append(".svg");

        // 添加高度参数
        boolean hasParams = false;
        Integer height = iconifyConfig.getDefaultHeight();
        if (height != null && height > 0) {
            url.append("?height=").append(height);
            hasParams = true;
        }

        // 添加颜色参数（如果配置了）
        String color = iconifyConfig.getDefaultColor();
        if (StrUtil.isNotBlank(color)) {
            url.append(hasParams ? "&" : "?")
                    .append("color=")
                    .append(URLEncoder.encode(color, StandardCharsets.UTF_8));
        }

        return url.toString();
    }

    /**
     * 获取去掉结尾斜杠的 API 基础地址
     */
    private String getApiBaseUrl() {
        String apiUrl = iconifyConfig.getApiUrl();
        if (StrUtil.isBlank(apiUrl)) {
            apiUrl = "https://api.iconify.design";
        }
        while (apiUrl.endsWith("/")) {
            apiUrl = apiUrl.substring(0, apiUrl.length() - 1);
        }
        return apiUrl;
    }
}
