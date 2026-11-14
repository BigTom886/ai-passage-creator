package com.wc.ai_passage_creator.agent;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.wc.ai_passage_creator.model.dto.ArticleState.ImageRequirement;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImageResult;

import com.wc.ai_passage_creator.service.ImageService;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class ImageAgentService {

    private final ImageService imageService;

    public ImageAgentService(ImageService imageService) {
        this.imageService = imageService;
    }

    /**
     * 按需求列表逐张取图，返回与需求一一对应的结果
     */
    public List<ImageResult> fetch(List<ImageRequirement> requirements)
    {
        List<ImageResult> results=new ArrayList<>();
        for(ImageRequirement req:requirements)
        {
            results.add(fetch(req));
        }
        return results;
    }

    /**
     * 取单张图，便于流水线逐张推送 IMAGE_COMPLETE 事件
     */
    public ImageResult fetch(ImageRequirement req)
    {
        ImageResult result=new ImageResult();
        result.setPosition(req.getPosition());
        result.setSectionTitle(req.getSectionTitle());
        result.setKeywords(req.getKeywords());
        try
        {
            String url=imageService.searchImage(req.getKeywords());
            result.setUrl(url);
            result.setMethod("pexels");
        }catch(Exception e)
        {
            // 单张失败不影响其它图片，回退到 Picsum
            log.warn("Pexels配图失败,使用Picsum, position={}, keywords={}", req.getPosition(), req.getKeywords(), e);
            result.setUrl(fallbackUrl(req));
            result.setMethod("picsum");
        }
        return result;
    }

    private String fallbackUrl(ImageRequirement req)
    {
        String seed="article"+req.getPosition()+"-"+Math.abs(String.valueOf(req.getKeywords()).hashCode());

        //封面使用16：9  正文使用4：3
        String size="cover".equals(req.getType())?"1200/630":"1200/800";
        return "https://picsum.photos/seed/"+seed+"/"+size;
    }
}
