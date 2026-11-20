package com.wc.ai_passage_creator.model.enums;

import lombok.Getter;

/**
 * 流水线阶段。
 *
 * 约定：不允许回退，阶段只能沿 CREATED → ... → COMPLETED 单向推进，
 * WAIT_* 表示「生成结束，等用户改稿并确认」，此时不占用线程。
 */
@Getter
public enum PipelinePhaseEnum {

    CREATED("已创建"),
    TITLE_GENERATING("正在生成标题"),
    WAIT_TITLE("等待确认标题"),
    OUTLINE_GENERATING("正在生成大纲"),
    WAIT_OUTLINE("等待确认大纲"),
    CONTENT_GENERATING("正在生成正文"),
    WAIT_CONTENT("等待确认正文"),
    IMAGE_GENERATING("正在生成配图"),
    COMPLETED("已完成"),
    FAILED("失败");

    private final String text;

    PipelinePhaseEnum(String text) {
        this.text = text;
    }

    /** 模型正在跑，占用线程池线程 */
    public boolean isGenerating() {
        return name().endsWith("_GENERATING");
    }

    /** 等用户改稿，不占线程 */
    public boolean isWaiting() {
        return name().startsWith("WAIT_");
    }

    /** 映射到 article.status，供列表筛选与前端轮询判断 */
    public String toStatus() {
        if (this == CREATED) {
            return "PENDING";
        }
        if (isGenerating()) {
            return "PROCESSING";
        }
        if (isWaiting()) {
            return "WAITING";
        }
        if (this == COMPLETED) {
            return "COMPLETED";
        }
        return "FAILED";
    }

    public static PipelinePhaseEnum resolve(String phase) {
        if (phase == null) {
            return CREATED;
        }
        try {
            return valueOf(phase);
        } catch (IllegalArgumentException e) {
            return CREATED;
        }
    }
}
