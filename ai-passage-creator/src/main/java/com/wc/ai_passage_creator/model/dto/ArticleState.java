package com.wc.ai_passage_creator.model.dto;

import java.io.Serializable;
import java.util.Arrays;
import java.util.List;

import com.wc.ai_passage_creator.model.entity.Article;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流水线上下文：贯穿5个智能体，逐步填充
 * 每个智能体的返回POJO都是这里的静态内部类，langchian4j可直接反序列化
 * ArticleState
 */
@Data
@NoArgsConstructor
public class ArticleState implements Serializable {

    /**
     * 任务ID
     */
    private String taskId;

    /**
     * 选题
     */
    private String topic;

    /**
     * 文章风格（ArticleStyleEnum.value），为空时按默认风格生成
     */
    private String style;

    /**
     * 本次允许使用的配图方式（ImageMethodEnum.value），为空表示不限制
     */
    private List<String> imageSources;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 状态
     */
     /** PENDING / PROCESSING / COMPLETED / FAILED */
    private String status;


    /**
     * 当前步骤
     */
    /** TITLE / OUTLINE / CONTENT / IMAGE_PLAN / IMAGE */
    private String currentStep;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 标题结果（智能体1输出），含有主标题和副标题
     */
    private TitleResult title;

    /**
     * 大纲结果（智能体2输出），章节列表
     */
    private OutlineResult outline;

    /**
     * 正文内容（智能体3输出），markdown格式输出，不含图片
     */
    private String content;


    /**
     * 图片计划（智能体4输出），配图需求
     */
    private List<ImageRequirement> imageRequirements;

    /**
     * 图片结果（智能体5输出），配图结果，与 imageRequirements 按 position 一一对应
     */
    private List<ImageResult> imageResults;


    /**
     * 封面图URL
     */
    private String coverImage;

    /**
     * 完整图文内容，由正文和配图合成，可直接渲染或导出
     */
    private String fullContent;



    private static final long serialVersionUID = 1L;
    //为什么必须加 static？
    // 因为这个类是被序列化到数据库的，如果不加 static，则会报错：java.io.NotSerializableException: com.wc.ai_passage_creator.model.dto.ArticleState$TitleResult


    /**
     * 标题结果
     */
    @Data
    @NoArgsConstructor 
    public static class TitleResult implements Serializable {
        private String mainTitle;
        private String subTitle;
    }

    /**
     * 大纲结果
     */
    @Data
    @NoArgsConstructor 
    public static class OutlineResult implements Serializable {
        private List<OutlineSection> sections;
    }

    /**
     * 大纲章节
     */
    @Data
    @NoArgsConstructor 
    public static class OutlineSection implements Serializable {
        private String title;
        private List<String> points;
    }


    //配图需求
    @Data 
    public static class ImageRequirement implements Serializable 
    {
        private Integer position; // 图的位置，从1开始
        private String type;      // 图的类型，如："cover"
        private String sectionTitle; // 图所属章节标题
        private String keywords;     // 图的关键词
        private String imageSource;  // 配图方式，取 ImageMethodEnum.value（如 PEXELS/ICONIFY/SVG_DIAGRAM），为空则默认图库检索
        private String prompt;       // AI 生图或示意图的提示词（imageSource 为生成型时使用）
        private String role;         // 排版角色：photo / icon / diagram / emoji
        private String description;  // 图片内容描述，合并时作为 alt 文本
    }
    
    //配图结果
    @Data 
    public static class ImageResult implements Serializable 
    {
        private Integer position; 
        private String url;
        private String method; // 图的生成方法，如："gpt"
        private String keywords; // 图的关键词
        private String sectionTitle; // 图所属章节标题
        private String description; // 图的描述，合并时作为 alt 文本
        private String type; // cover / inline，合并时用于识别封面
        private String role; // photo / icon / diagram / emoji，合并时用于选择排版方式
    }

    /**
     * 图片计划（该类存在的意义就是避免模型输出不支持输出数组，所以包裹一下）
     * ImagePlan
     */
    @Data
    @NoArgsConstructor
    public static class ImagePlan implements Serializable {
    private List<ImageRequirement> requirements;
    }


    /**
     * 当前流水线阶段（PipelinePhaseEnum）
     */
    private String phase;

        /**
     * 从数据库记录重建流水线上下文。
     * 每个阶段都是独立线程任务，不能依赖上一次调用的内存 state。
     */
    public static ArticleState from(Article article) {
        ArticleState state = new ArticleState();
        state.setTaskId(article.getTaskId());
        state.setTopic(article.getTopic());
        state.setStyle(article.getStyle());
        state.setUserId(article.getUserId());
        state.setStatus(article.getStatus());
        state.setPhase(article.getPhase());
        state.setContent(article.getContent());
        state.setCoverImage(article.getCoverImage());
        state.setImageSources(splitImageSources(article.getImageSources()));

        TitleResult title = new TitleResult();
        title.setMainTitle(article.getMainTitle());
        title.setSubTitle(article.getSubTitle());
        state.setTitle(title);

        if (StrUtil.isNotBlank(article.getOutline())) {
            state.setOutline(JSONUtil.toBean(article.getOutline(), OutlineResult.class));
        }
        if (StrUtil.isNotBlank(article.getImages())) {
            state.setImageResults(JSONUtil.toList(article.getImages(), ImageResult.class));
        }
        return state;
    }

    private static List<String> splitImageSources(String value) {
        if (StrUtil.isBlank(value)) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .toList();
    }


}
