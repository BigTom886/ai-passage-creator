package com.wc.ai_passage_creator.model.dto;

import java.io.Serializable;

import lombok.Data;

/** 人工确认标题 */
@Data
public class TitleConfirmRequest implements Serializable {
    private String mainTitle;
    private String subTitle;
}
