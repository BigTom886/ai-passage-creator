package com.wc.ai_passage_creator.model.dto;


import java.io.Serializable;

import lombok.Data;

/** 人工确认正文（Markdown 原文，不做任何转换） */
@Data
public class ContentConfirmRequest implements Serializable {
    private String content;
}
