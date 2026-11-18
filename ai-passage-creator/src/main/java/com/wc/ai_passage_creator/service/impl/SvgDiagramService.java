package com.wc.ai_passage_creator.service.impl;

import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Service;

import com.wc.ai_passage_creator.config.SvgDiagramConfig;
import com.wc.ai_passage_creator.constant.PromptConstant;
import com.wc.ai_passage_creator.model.dto.ImageData;
import com.wc.ai_passage_creator.model.dto.ImageRequest;
import com.wc.ai_passage_creator.model.enums.ImageMethodEnum;
import com.wc.ai_passage_creator.service.ImageService;

import cn.hutool.core.util.StrUtil;
import dev.langchain4j.model.openai.OpenAiChatModel;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

/**
 * SVG 概念示意图生成服务
 * 使用 AI 生成 SVG 代码，适合概念示意、思维导图样式、关系展示等场景
 *
 */
@Service
@Slf4j
public class SvgDiagramService implements ImageService {

    @Resource
    private SvgDiagramConfig svgDiagramConfig;

    @Resource
    private OpenAiChatModel chatModel;

    @Override
    public ImageData getImageData(ImageRequest request) {
        String requirement = request == null ? null : request.getEffectiveParam(true);
        return generateSvgDiagramData(requirement);
    }

    /**
     * 生成 SVG 概念示意图数据
     *
     * @param requirement 示意图需求描述
     * @return ImageData 包含 SVG 字节数据，生成失败返回 null
     */
    public ImageData generateSvgDiagramData(String requirement) {
        if (StrUtil.isBlank(requirement)) {
            log.warn("SVG 图表需求为空");
            return null;
        }

        try {
            // 1. 调用 LLM 生成 SVG 代码
            String svgCode = callLlmToGenerateSvg(requirement);

            if (StrUtil.isBlank(svgCode)) {
                log.error("LLM 未生成 SVG 代码");
                return null;
            }

            // 2. 验证 SVG 格式
            if (!isValidSvg(svgCode)) {
                log.error("生成的 SVG 代码格式无效, size={}", svgCode.length());
                return null;
            }

            // 3. 转换为字节数据
            byte[] svgBytes = svgCode.getBytes(StandardCharsets.UTF_8);

            log.info("SVG 概念示意图生成成功, size={} bytes, viewBox={}x{}",
                    svgBytes.length,
                    svgDiagramConfig.getDefaultWidth(),
                    svgDiagramConfig.getDefaultHeight());
            return ImageData.fromBytes(svgBytes, "image/svg+xml");

        } catch (Exception e) {
            log.error("SVG 概念示意图生成异常, requirement={}", requirement, e);
            return null;
        }
    }

    /**
     * 调用 LLM 生成 SVG 代码
     */
    private String callLlmToGenerateSvg(String requirement) {
        String prompt = PromptConstant.SVG_DIAGRAM_GENERATION_PROMPT
                .replace("{requirement}", requirement);

        log.info("开始调用 LLM 生成 SVG 概念示意图");

        String svgCode = chatModel.chat(prompt);

        // 提取 SVG 代码（移除可能的 markdown 代码块标记）
        return extractSvgCode(svgCode);
    }

    /**
     * 提取 SVG 代码（去除 markdown 代码块）
     */
    private String extractSvgCode(String text) {
        if (StrUtil.isBlank(text)) {
            return null;
        }

        // 去除 markdown 代码块标记
        String cleaned = text.replace("```xml", "").replace("```svg", "").replace("```", "").trim();

        // 确保包含 XML 声明
        if (!cleaned.startsWith("<?xml") && cleaned.contains("<svg")) {
            cleaned = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" + cleaned;
        }

        return cleaned;
    }

    /**
     * 校验是否为完整的 SVG 文档
     */
    private boolean isValidSvg(String svgCode) {
        if (StrUtil.isBlank(svgCode)) {
            return false;
        }
        String lower = svgCode.toLowerCase();
        return lower.contains("<svg") && lower.contains("</svg>");
    }

    @Override
    public ImageMethodEnum getMethod() {
        return ImageMethodEnum.SVG_DIAGRAM;
    }
}
