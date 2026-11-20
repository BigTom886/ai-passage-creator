package com.wc.ai_passage_creator.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.wc.ai_passage_creator.service.ArticleService;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;

/**
 * 启动时清理被中断的生成任务。
 *
 * <p>生成流水线跑在进程内的线程池里，服务重启会直接中断，数据库状态会永远停在
 * PENDING / PROCESSING，前端详情页则会一直轮询。启动时统一标记为失败。</p>
 *
 * <p>注意：这里假设单实例部署；多实例部署时会把其它实例仍在执行的任务误判为失败，
 * 需要改成基于更新时间的心跳判断。</p>
 */
@Component
@Slf4j
public class StaleArticleRecovery implements ApplicationRunner {

    @Resource
    private ArticleService articleService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int count = articleService.failInterruptedTasks();
            if (count > 0) {
                log.warn("启动清理：{} 个未完成的生成任务已被标记为失败", count);
            }
        } catch (Exception e) {
            log.error("启动清理未完成生成任务失败", e);
        }
    }
}
