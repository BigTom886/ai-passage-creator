package com.wc.ai_passage_creator.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.wc.ai_passage_creator.model.entity.Article;

@Mapper
public interface ArticleMapper extends BaseMapper<Article> {
}

