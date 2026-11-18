package com.wc.ai_passage_creator.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.wc.ai_passage_creator.constant.ArticleConstant;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.model.dto.ImageData;
import com.wc.ai_passage_creator.model.dto.ImageRequest;
import com.wc.ai_passage_creator.model.enums.ImageMethodEnum;
import com.wc.ai_passage_creator.service.ImageService;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;

/**
 * 基于 Pexels 图库的图片服务实现。
 */
@Service
@Primary
public class PexelsService implements ImageService {

    private final RestClient restClient;

    public PexelsService(@Value("${pexels.base-url}") String baseUrl,
                         @Value("${pexels.api-key}") String apiKey) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", apiKey)
                .build();
    }

    @Override
    public ImageData getImageData(ImageRequest request) {
        String keywords = request == null ? null : request.getEffectiveParam(false);
        if (StrUtil.isBlank(keywords)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "图片搜索关键词不能为空");
        }
        return ImageData.fromUrl(searchPexelsImage(keywords));
    }

    @Override
    public ImageMethodEnum getMethod() {
        return ImageMethodEnum.PEXELS;
    }

    /**
     * 调用 Pexels 搜索接口，返回第一张横图的地址
     *
     * @param keywords 关键词
     */
    private String searchPexelsImage(String keywords) {
        String body = restClient.get()
                .uri(uriBuilder -> uriBuilder.path("/search")
                        .queryParam("query", keywords)
                        .queryParam("per_page", ArticleConstant.PEXELS_PER_PAGE)
                        .queryParam("orientation", ArticleConstant.PEXELS_ORIENTATION_LANDSCAPE)
                        .build())
                .retrieve()
                .body(String.class);

        if (StrUtil.isBlank(body)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "Pexels 返回结果为空：" + keywords);
        }

        JSONArray photos = JSONUtil.parseObj(body).getJSONArray("photos");
        if (photos == null || photos.isEmpty()) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "未搜索到图片：" + keywords);
        }

        String imageUrl = photos.getJSONObject(0).getJSONObject("src").getStr("large");
        if (StrUtil.isBlank(imageUrl)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "Pexels 图片地址为空：" + keywords);
        }
        return imageUrl;
    }
}
