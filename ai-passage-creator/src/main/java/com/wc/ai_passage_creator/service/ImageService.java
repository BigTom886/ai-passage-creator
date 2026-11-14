package com.wc.ai_passage_creator.service;

/**
 * 图片服务抽象。
 *
 * <p>目前由 Pexels 实现（{@code ImageServiceImpl}）。
 * 以后如果换成其他图库、对象存储或 AI 生图服务，只需要新增一个实现类，
 * 上层 {@code ImageAgentService} 和 Controller 都不用改。</p>
 */
public interface ImageService {

    /**
     * 按关键词获取一张图片的地址。
     *
     * @param keywords 搜索关键词
     * @return 图片 URL
     */
    String searchImage(String keywords);
}
