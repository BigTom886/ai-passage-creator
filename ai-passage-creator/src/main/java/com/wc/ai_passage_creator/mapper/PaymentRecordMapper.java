package com.wc.ai_passage_creator.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.mybatisflex.core.BaseMapper;
import com.wc.ai_passage_creator.model.entity.PaymentRecord;

/**
 * 支付记录 Mapper
 *
 * @author <a href="https://codefather.cn">编程导航学习圈</a>
 */
@Mapper
public interface PaymentRecordMapper extends BaseMapper<PaymentRecord> {
}

