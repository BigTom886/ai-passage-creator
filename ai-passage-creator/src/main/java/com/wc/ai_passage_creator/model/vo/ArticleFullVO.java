package com.wc.ai_passage_creator.model.vo;

import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 完整文章视图：正文与配图在查看时按需合成为 Markdown。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ArticleFullVO implements Serializable {

    /**
     * 主标题
     */
    private String mainTitle;

    /**
     * 副标题
     */
    private String subTitle;

    /**
     * 带配图的 Markdown 全文
     */
    private String fullContent;

    private static final long serialVersionUID = 1L;
}
