package com.wc.ai_passage_creator.model.enums;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import lombok.Getter;

/**
 * 文章风格枚举。
 *
 * <p>{@code promptGuide} 会被拼进各智能体的提示词，是风格差异的唯一来源：
 * 新增风格只需要在这里加一个枚举值，不用改 Prompt 模板和流水线。</p>
 */
@Getter
public enum ArticleStyleEnum {

    TECH("tech", "科技风格",
            "语言专业克制，可以使用专业术语，但首次出现要用一句通俗的话解释；"
                    + "多用数据、因果和对比论证；段落偏短，少用第一人称；避免口语化感叹句。"),

    EMOTIONAL("emotional", "情感风格",
            "多用第一人称或第二人称叙述，重视具体场景与细节（时间、地点、动作、内心感受）；"
                    + "段落长短交替，允许适度抒情；避免讲道理式的说教口吻。"),

    EDUCATIONAL("educational", "教育风格",
            "总分总结构，先给结论再展开；概念先定义、再举例、最后总结；"
                    + "语气耐心克制，多用类比和步骤化表达；避免夸张标题党和网络热词。"),

    HUMOROUS("humorous", "轻松幽默风格",
            "口语化表达，多用比喻、反转、自嘲和适度夸张；句子偏短，节奏快；"
                    + "可以适度使用网络热词，但每个词只用一次；避免正式书面语和长难句。");

    /**
     * 未指定风格时使用的默认值
     */
    public static final ArticleStyleEnum DEFAULT = EDUCATIONAL;

    private final String value;
    private final String text;

    /**
     * 提示词风格要求，直接拼进各智能体的用户消息
     */
    private final String promptGuide;

    ArticleStyleEnum(String value, String text, String promptGuide) {
        this.value = value;
        this.text = text;
        this.promptGuide = promptGuide;
    }

    /**
     * 获取所有值列表
     */
    public static List<String> getValues() {
        return Arrays.stream(values())
                .map(ArticleStyleEnum::getValue)
                .collect(Collectors.toList());
    }

    /**
     * 根据 value 获取枚举
     */
    public static ArticleStyleEnum getEnumByValue(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        for (ArticleStyleEnum styleEnum : values()) {
            if (styleEnum.getValue().equals(value)) {
                return styleEnum;
            }
        }
        return null;
    }

    /**
     * 校验是否为有效的风格值（允许为空，表示使用默认风格）
     */
    public static boolean isValid(String value) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        return getEnumByValue(value) != null;
    }

    /**
     * 解析风格，非法或为空时返回默认风格
     */
    public static ArticleStyleEnum resolve(String value) {
        ArticleStyleEnum styleEnum = getEnumByValue(value);
        return styleEnum == null ? DEFAULT : styleEnum;
    }
}
