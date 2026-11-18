package com.wc.ai_passage_creator.service.impl;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;

import com.wc.ai_passage_creator.config.EmojiPackConfig;
import com.wc.ai_passage_creator.model.dto.ImageData;
import com.wc.ai_passage_creator.model.dto.ImageRequest;
import com.wc.ai_passage_creator.model.enums.ImageMethodEnum;
import com.wc.ai_passage_creator.service.ImageService;

import cn.hutool.core.util.StrUtil;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

/**
 * 表情包检索服务（基于 Bing 图片搜索）
 * 程序自动在关键词后拼接"表情包"进行搜索
 *
 * @author <a href="https://codefather.cn">编程导航学习圈</a>
 */
@Service
@Slf4j
public class EmojiPackService implements ImageService {

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";

    @Resource
    private EmojiPackConfig emojiPackConfig;

    @Override
    public ImageData getImageData(ImageRequest request) {
        String keywords = request == null ? null : request.getEffectiveParam(false);
        if (StrUtil.isBlank(keywords)) {
            log.warn("表情包搜索关键词为空");
            return null;
        }

        String imageUrl = searchBingImage(keywords.trim());
        return imageUrl == null ? null : ImageData.fromUrl(imageUrl);
    }

    @Override
    public ImageMethodEnum getMethod() {
        return ImageMethodEnum.EMOJI_PACK;
    }

    /**
     * 抓取 Bing 图片搜索结果，返回第一张可用表情包地址
     *
     * @param keywords 关键词
     * @return 图片 URL，失败返回 null
     */
    private String searchBingImage(String keywords) {
        try {
            // 1. 构建搜索词（程序固定拼接"表情包"后缀）
            String searchText = keywords + StrUtil.blankToDefault(emojiPackConfig.getSuffix(), "表情包");
            log.info("表情包搜索: {} -> {}", keywords, searchText);

            // 2. 构建搜索 URL
            String fetchUrl = buildSearchUrl(searchText);

            // 3. 使用 Jsoup 获取页面（Bing 异步接口要求带浏览器 UA 和 Referer）
            Document document = Jsoup.connect(fetchUrl)
                    .timeout(emojiPackConfig.getTimeout())
                    .userAgent(USER_AGENT)
                    .header("Referer", "https://cn.bing.com/")
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    .get();

            // 4. 定位图片容器并提取图片
            String imageUrl = extractImageUrl(document, keywords);
            if (imageUrl == null) {
                return null;
            }

            log.info("表情包检索成功: {} -> {}", keywords, imageUrl);
            return imageUrl;
        } catch (Exception e) {
            log.error("表情包检索异常, keywords={}", keywords, e);
            return null;
        }
    }

    /**
     * 从搜索结果页面提取第一张可用图片地址
     */
    private String extractImageUrl(Document document, String keywords) {
        Element container = document.getElementsByClass("dgControl").first();
        if (container == null) {
            log.warn("Bing 未找到图片容器, keywords={}", keywords);
            return null;
        }

        Elements imgElements = container.select("img.mimg");
        if (imgElements.isEmpty()) {
            log.warn("Bing 未检索到表情包, keywords={}", keywords);
            return null;
        }

        for (Element img : imgElements) {
            String candidate = StrUtil.blankToDefault(img.attr("src"), img.attr("data-src"));
            String normalized = normalizeImageUrl(candidate);
            if (normalized != null) {
                return stripSizeParams(normalized);
            }
        }

        log.warn("Bing 搜索结果中没有有效的图片地址, keywords={}", keywords);
        return null;
    }

    /**
     * 构建 Bing 图片搜索 URL
     */
    private String buildSearchUrl(String searchText) {
        String encodedText = URLEncoder.encode(searchText, StandardCharsets.UTF_8);
        // 必须添加 mmasync=1 参数，否则返回的是整页而不是异步图片片段
        return String.format("%s?q=%s&mmasync=1",
                emojiPackConfig.getSearchUrl(),
                encodedText);
    }

    /**
     * 规范化图片地址：补全协议、过滤相对路径与 data URI
     *
     * @return 可直接访问的绝对 URL，无法识别时返回 null
     */
    private String normalizeImageUrl(String url) {
        if (StrUtil.isBlank(url)) {
            return null;
        }
        String trimmed = url.trim();
        if (trimmed.startsWith("//")) {
            return "https:" + trimmed;
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed;
        }
        return null;
    }

    /**
     * 去掉 Bing 缩略图 URL 中的宽高参数（w/h），保留 id、pid 等必要参数
     */
    private String stripSizeParams(String url) {
        int questionMarkIndex = url.indexOf('?');
        if (questionMarkIndex < 0) {
            return url;
        }

        String base = url.substring(0, questionMarkIndex);
        String query = url.substring(questionMarkIndex + 1);
        String filteredQuery = Arrays.stream(query.split("&"))
                .filter(StrUtil::isNotBlank)
                .filter(param -> {
                    String name = param.split("=", 2)[0];
                    return !"w".equalsIgnoreCase(name) && !"h".equalsIgnoreCase(name);
                })
                .collect(Collectors.joining("&"));

        return filteredQuery.isEmpty() ? base : base + "?" + filteredQuery;
    }
}
