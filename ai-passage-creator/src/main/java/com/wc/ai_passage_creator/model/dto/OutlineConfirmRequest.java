package com.wc.ai_passage_creator.model.dto;

import java.io.Serializable;
import java.util.List;

import lombok.Data;

/** 人工确认大纲：只传章节标题和要点，顺序即章节顺序 */
@Data
public class OutlineConfirmRequest implements Serializable {
    private List<ArticleState.OutlineSection> sections;
}
