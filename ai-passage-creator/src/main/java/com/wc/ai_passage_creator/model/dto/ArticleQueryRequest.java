package com.wc.ai_passage_creator.model.dto;


import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

import com.wc.ai_passage_creator.common.PageRequest;

/**
 * 查询文章请求
 *
 * @author <a href="https://codefather.cn">编程导航学习圈</a>
 */
@EqualsAndHashCode(callSuper = true)
@Data
public class ArticleQueryRequest extends PageRequest implements Serializable {

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 状态
     */
    private String status;

    /**
     * 搜索关键字：同时对 topic 和 mainTitle 做模糊匹配
     */
    private String searchKey;

    private static final long serialVersionUID = 1L;
}