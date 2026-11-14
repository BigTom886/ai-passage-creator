package com.wc.ai_passage_creator.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.wc.ai_passage_creator.model.entity.User;

/**
 * 用户 Mapper
 *
 * MyBatis-Flex 会扫描自动配置包（com.wc.ai_passage_creator）下带 @Mapper 注解的接口，
 * 因此本接口无需再手动 @MapperScan。
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
}
