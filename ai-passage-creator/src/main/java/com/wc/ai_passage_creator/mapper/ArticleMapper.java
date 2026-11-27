package com.wc.ai_passage_creator.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.mybatisflex.core.BaseMapper;
import com.wc.ai_passage_creator.model.entity.Article;

@Mapper
public interface ArticleMapper extends BaseMapper<Article> {

    /**
     * 统计用户在指定时间之后创建的任务数。
     *
     * <p>故意不走 MyBatis-Flex 的查询条件：实体配置了逻辑删除，普通 count 会跳过
     * 已删除的文章，用户删掉文章就能把额度刷回来。这里直接查物理行。</p>
     */
    @Select("SELECT COUNT(*) FROM article WHERE userId = #{userId} AND createTime >= #{startOfDay}")
    long countCreatedSinceIncludingDeleted(@Param("userId") Long userId,
            @Param("startOfDay") LocalDateTime startOfDay);
}

