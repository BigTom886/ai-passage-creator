package com.wc.ai_passage_creator.agent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.springframework.stereotype.Service;

import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.dto.ArticleState.ImageRequirement;
import com.wc.ai_passage_creator.model.dto.ImageRequest;
import com.wc.ai_passage_creator.model.enums.ImageMethodEnum;
import com.wc.ai_passage_creator.model.enums.SseMessageTypeEnum;
import com.wc.ai_passage_creator.service.ImageServiceStrategy;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 智能体5：配图生成。
 * 通过 {@link ImageServiceStrategy} 按 imageSource 选择具体配图方式，
 * 生成结果统一上传 COS，失败时降级为 Picsum 随机图。
 */
@Service
@Slf4j
public class ImageAgentService {

    private final ImageServiceStrategy imageServiceStrategy;

    public ImageAgentService(ImageServiceStrategy imageServiceStrategy) {
        this.imageServiceStrategy = imageServiceStrategy;
    }

    /**
     * 生成配图（串行执行，支持混用多种配图方式，统一上传到 COS）
     *
     * @param state         流水线上下文
     * @param streamHandler SSE 消息推送回调，可为 null
     */
    public void agent5GenerateImages(ArticleState state, Consumer<String> streamHandler) {
        List<ImageRequirement> requirements = state.getImageRequirements() == null
                ? List.of() : state.getImageRequirements();
        List<ArticleState.ImageResult> imageResults = new ArrayList<>();
        int total = requirements.size();

        for (int i = 0; i < total; i++) {
            ImageRequirement requirement = requirements.get(i);
            String imageSource = requirement.getImageSource();
            log.info("智能体5：开始获取配图, position={}, imageSource={}, keywords={}",
                    requirement.getPosition(), imageSource, requirement.getKeywords());

            // 构建图片请求对象
            ImageRequest imageRequest = ImageRequest.builder()
                    .keywords(requirement.getKeywords())
                    .prompt(requirement.getPrompt())
                    .position(requirement.getPosition())
                    .type(requirement.getType())
                    .build();

            // 使用策略模式获取图片并统一上传到 COS
            ImageServiceStrategy.ImageResult result =
                    imageServiceStrategy.getImageAndUpload(imageSource, imageRequest);

            String cosUrl = result == null ? null : result.getUrl();
            ImageMethodEnum method = result == null ? null : result.getMethod();

            // 上游已经做过降级，这里再兜一层，避免把空地址写进文章
            if (StrUtil.isBlank(cosUrl)) {
                log.warn("配图获取或上传失败，使用 Picsum 降级, position={}", requirement.getPosition());
                cosUrl = fallbackUrl(requirement);
                method = ImageMethodEnum.getFallbackMethod();
            }

            ArticleState.ImageResult imageResult = buildImageResult(requirement, cosUrl, method);
            imageResults.add(imageResult);

            // 推送单张配图完成（前端按 { index, total, image } 解析）
            if (streamHandler != null) {
                Map<String, Object> data = new HashMap<>();
                data.put("index", i + 1);
                data.put("total", total);
                data.put("image", imageResult);
                streamHandler.accept(SseMessageTypeEnum.IMAGE_COMPLETE.getStreamingPrefix()
                        + JSONUtil.toJsonStr(data));
            }

            log.info("智能体5：配图获取并上传成功, position={}, method={}, cosUrl={}",
                    requirement.getPosition(), method == null ? null : method.getValue(), cosUrl);
        }

        state.setImageResults(imageResults);

        // 封面：优先 type=cover，缺失时用第一张兜底
        ArticleState.ImageResult cover = imageResults.stream()
                .filter(item -> "cover".equalsIgnoreCase(item.getType()))
                .findFirst()
                .orElse(imageResults.isEmpty() ? null : imageResults.get(0));
        if (cover != null) {
            state.setCoverImage(cover.getUrl());
        }

        log.info("智能体5：所有配图生成并上传完成, count={}, coverImage={}",
                imageResults.size(), state.getCoverImage());
    }

    /**
     * 组装配图结果
     */
    private ArticleState.ImageResult buildImageResult(ImageRequirement requirement, String url,
                                                      ImageMethodEnum method) {
        ArticleState.ImageResult imageResult = new ArticleState.ImageResult();
        imageResult.setPosition(requirement.getPosition());
        imageResult.setUrl(url);
        imageResult.setMethod(method == null ? null : method.getValue());
        imageResult.setKeywords(requirement.getKeywords());
        imageResult.setSectionTitle(requirement.getSectionTitle());
        imageResult.setType(requirement.getType());
        imageResult.setRole(requirement.getRole());
        imageResult.setDescription(requirement.getDescription());
        return imageResult;
    }

    /**
     * 降级图片地址：seed 由位置和关键词决定，保证同一篇文章重试时拿到同一张图
     */
    private String fallbackUrl(ImageRequirement req) {
        String seed = "article" + req.getPosition() + "-"
                + Math.abs(String.valueOf(req.getKeywords()).hashCode());

        // 封面使用 16:9，正文使用 3:2
        String size = "cover".equalsIgnoreCase(req.getType()) ? "1200/630" : "1200/800";
        return "https://picsum.photos/seed/" + seed + "/" + size;
    }
}
