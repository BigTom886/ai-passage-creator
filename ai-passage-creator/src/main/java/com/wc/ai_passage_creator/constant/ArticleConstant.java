package com.wc.ai_passage_creator.constant;

public interface ArticleConstant {

    /**
     * 非会员每天可发起的文章生成次数上限
     */
    int FREE_DAILY_ARTICLE_LIMIT = 10;

    /**
     * SSE 连接超时时间（毫秒）：30分钟
     */
    long SSE_TIMEOUT_MS = 30 * 60 * 1000L;
    
    /**
     * SSE 重连时间（毫秒）：3秒
     */
    long SSE_RECONNECT_TIME_MS = 3000L;

    /**
     * 正文流式生成超时（毫秒）：10分钟
     */
    long CONTENT_STREAM_TIMEOUT_MS = 10 * 60 * 1000L;

    /**
     * 大纲流式生成超时（毫秒）：3分钟
     */
    long OUTLINE_STREAM_TIMEOUT_MS = 3 * 60 * 1000L;

    // region Pexels 相关常量
    
    /**
     * Pexels API 地址
     */
    String PEXELS_API_URL = "https://api.pexels.com/v1/search";
    
    /**
     * Pexels 每页返回数量
     */
    int PEXELS_PER_PAGE = 1;
    
    /**
     * Pexels 图片方向：横向
     */
    String PEXELS_ORIENTATION_LANDSCAPE = "landscape";
    
    // endregion
    
    // region Picsum 相关常量
    
    /**
     * Picsum 随机图片 URL 模板
     */
    String PICSUM_URL_TEMPLATE = "https://picsum.photos/800/600?random=%d";
    
    // endregion


    // region Bing 表情包相关常量

    /**
     * Bing 图片搜索地址
     */
    String BING_IMAGE_SEARCH_URL = "https://cn.bing.com/images/async";
    
    /**
     * 表情包关键词后缀（程序固定拼接）
     */
    String EMOJI_PACK_SUFFIX = "表情包";
    
    /**
     * Bing 图片搜索每批最大数量
     */
    int BING_MAX_IMAGES = 30;
    
    // endregion

    // region SVG 概念示意图相关常量

    /**
     * SVG 默认画布宽度（与 Prompt 中的 viewBox 保持一致）
     */
    int SVG_DEFAULT_WIDTH = 800;

    /**
     * SVG 默认画布高度（与 Prompt 中的 viewBox 保持一致）
     */
    int SVG_DEFAULT_HEIGHT = 600;

    // endregion

}
