package com.wc.ai_passage_creator.model.vo;

import java.io.Serial;
import java.io.Serializable;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文章创作配额（按天统计）。
 *
 * <p>会员 / 管理员 unlimited = true，limit 与 remaining 为 null；
 * 普通用户 limit 固定为 {@code ArticleConstant.FREE_DAILY_ARTICLE_LIMIT}。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArticleQuotaVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 是否不限次数（会员 / 管理员）
     */
    private boolean unlimited;

    /**
     * 每日上限，会员为 null
     */
    private Integer limit;

    /**
     * 今日已用次数
     */
    private Integer used;

    /**
     * 今日剩余次数，会员为 null
     */
    private Integer remaining;
}
