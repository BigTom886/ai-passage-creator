package com.wc.ai_passage_creator.model.vo;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.BeanUtils;

import com.wc.ai_passage_creator.model.dto.ArticleState;
import com.wc.ai_passage_creator.model.entity.Article;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import lombok.Data;

/**
 * 文章视图：把 article 表里的 JSON 字符串字段转成前端可直接使用的对象。
 */
@Data
public class ArticleVO implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 任务ID
     */
    private String taskId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 选题
     */
    private String topic;

    /**
     * 文章风格：tech / emotional / educational / humorous
     */
    private String style;

    /**
     * 用户补充描述（当前未使用，预留）
     */
    private String userDescription;

    /**
     * 主标题
     */
    private String mainTitle;

    /**
     * 副标题
     */
    private String subTitle;

    /**
     * 标题方案列表（当前流水线只生成一套主/副标题，预留）
     */
    private List<TitleOption> titleOptions;

    /**
     * 大纲（把数据库里的 JSON 字符串解析成对象列表）
     */
    private List<OutlineItem> outline;

    /**
     * 正文
     */
    private String content;

    /**
     * 完整图文（含配图）
     */
    private String fullContent;

    /**
     * 封面图 URL
     */
    private String coverImage;

    /**
     * 配图列表（把数据库里的 JSON 字符串解析成对象列表）
     */
    private List<ImageItem> images;

    /**
     * 状态
     */
    private String status;

    /**
     * 当前阶段（当前未使用，预留）
     */
    private String phase;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 完成时间
     */
    private LocalDateTime completedTime;

    /**
     * 标题方案
     */
    @Data
    public static class TitleOption implements Serializable {
        private String mainTitle;
        private String subTitle;
    }

    /**
     * 大纲项
     */
    @Data
    public static class OutlineItem implements Serializable {
        private Integer section;
        private String title;
        private List<String> points;
    }

    /**
     * 配图项
     */
    @Data
    public static class ImageItem implements Serializable {
        private Integer position;
        private String url;
        private String method;
        private String keywords;
        private String sectionTitle;
        private String description;
    }

    /**
     * 实体转视图。
     *
     * @param article 文章实体
     * @return 文章视图，article 为 null 时返回 null
     */
    public static ArticleVO objToVo(Article article) {
        if (article == null) {
            return null;
        }

        ArticleVO articleVO = new ArticleVO();
        // outline / images 在实体里是 JSON 字符串，类型对不上，BeanUtils 会自动跳过
        BeanUtils.copyProperties(article, articleVO);

        articleVO.setOutline(parseOutline(article.getOutline()));
        articleVO.setImages(parseImages(article.getImages()));
        return articleVO;
    }

    /**
     * 数据库里存的是 OutlineResult 的 JSON：{"sections":[{"title":"...","points":[...]}]}
     */
    private static List<OutlineItem> parseOutline(String outlineJson) {
        if (StrUtil.isBlank(outlineJson)) {
            return null;
        }
        ArticleState.OutlineResult outline = JSONUtil.toBean(outlineJson, ArticleState.OutlineResult.class);
        if (outline == null || outline.getSections() == null) {
            return null;
        }

        List<OutlineItem> items = new ArrayList<>();
        List<ArticleState.OutlineSection> sections = outline.getSections();
        for (int i = 0; i < sections.size(); i++) {
            ArticleState.OutlineSection section = sections.get(i);
            OutlineItem item = new OutlineItem();
            item.setSection(i + 1);
            item.setTitle(section.getTitle());
            item.setPoints(section.getPoints());
            items.add(item);
        }
        return items;
    }

    /**
     * 数据库里存的是 List<ImageResult> 的 JSON 数组
     */
    private static List<ImageItem> parseImages(String imagesJson) {
        if (StrUtil.isBlank(imagesJson)) {
            return null;
        }
        return JSONUtil.toList(imagesJson, ImageItem.class);
    }

    private static final long serialVersionUID = 1L;
}
