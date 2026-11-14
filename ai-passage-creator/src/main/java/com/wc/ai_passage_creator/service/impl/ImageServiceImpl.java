package com.wc.ai_passage_creator.service.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.service.ImageService;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONUtil;

/**
 * 基于 Pexels 图库的图片服务实现。
 */
@Service
public class ImageServiceImpl implements ImageService {

    private final RestClient restClient;

    public ImageServiceImpl(@Value("${pexels.base-url}") String baseUrl,
                            @Value("${pexels.api-key}") String apiKey) {
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", apiKey)
                .build();
    }

    /**
     * 按关键词搜索图片，返回第一张横图的地址
     * @param keywords 关键词
     */
    @Override
    public String searchImage(String keywords)
    {
        String body=restClient.get()
            .uri(uriBuilder->uriBuilder.path("/search")
            .queryParam("query", keywords)
            .queryParam("per_page", 1)
            .queryParam("orientation", "landscape")
            .build())
            .retrieve()
            .body(String.class);

        JSONArray photos=JSONUtil.parseObj(body).getJSONArray("photos");
        if(photos==null||photos.isEmpty())
        {
            throw new BusinessException(ErrorCode.OPERATION_ERROR,"未搜索到图片："+keywords);
        }

        return photos.getJSONObject(0).getJSONObject("src").getStr("large");
    }

}
