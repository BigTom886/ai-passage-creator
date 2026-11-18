package com.wc.ai_passage_creator.service;

import com.wc.ai_passage_creator.constant.ArticleConstant;
import com.wc.ai_passage_creator.model.dto.ImageData;
import com.wc.ai_passage_creator.model.dto.ImageRequest;
import com.wc.ai_passage_creator.model.enums.ImageMethodEnum;

/**
 * 图片服务抽象。
 *
 * <p>实现类只需实现 {@link #getImageData(ImageRequest)} 与 {@link #getMethod()}，
 * 其余能力由默认方法提供。目前由 Pexels（{@code PexelsService}）与
 * Mermaid（{@code MermaidService}）实现；新增图库、AI 生图或对象存储实现时，
 * 上层 {@code ImageAgentService}、{@code ImageServiceStrategy} 都无需改动。</p>
 */
public interface ImageService {

    /**
     * 按请求获取图片数据（统一入口）。
     *
     * @param request 图片请求对象，包含 keywords、prompt 等参数
     * @return 图片数据；获取失败返回 null
     */
    ImageData getImageData(ImageRequest request);

    /**
     * 获取图片服务类型，用于 {@code ImageServiceStrategy} 注册与路由。
     */
    ImageMethodEnum getMethod();

    /**
     * 按请求获取图片地址的便捷方法（仅适用于返回 URL 的实现）。
     *
     * @param request 图片请求对象
     * @return 图片 URL；无 URL（如返回字节数据）或获取失败时返回 null
     */
    default String getImageUrl(ImageRequest request) {
        ImageData imageData = getImageData(request);
        return imageData == null ? null : imageData.getUrl();
    }

    /**
     * 获取降级图片地址。
     *
     * @param position 位置序号，用于生成唯一的随机图片
     * @return 降级图片 URL
     */
    default String getFallbackImage(int position) {
        return String.format(ArticleConstant.PICSUM_URL_TEMPLATE, position);
    }

    /**
     * 判断服务是否可用，需要健康检查的实现可以覆盖此方法。
     */
    default boolean isAvailable() {
        return true;
    }
}
