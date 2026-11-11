package com.wc.ai_passage_creator.service.impl;

import java.util.List;

import org.springframework.data.domain.Page;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import com.wc.ai_passage_creator.common.PageRequest;
import com.wc.ai_passage_creator.dto.UserQueryRequest;
import com.wc.ai_passage_creator.entity.User;
import com.wc.ai_passage_creator.vo.LoginUserVO;
import com.wc.ai_passage_creator.vo.UserVO;

import jakarta.servlet.http.HttpServletRequest;

public interface UserService extends IService<User> {

    /**
     * 用户注册
     * @param userAccount 用户账号
     * @param userPassword 用户密码
     * @param checkPassword 确认密码
     * @return 用户ID
     */
    public long userRegister(String userAccount, String userPassword, String checkPassword);


    /**
     * 获取加密后的密码
     * @param userPassword  用户密码
     * @return 加密后的密码
     */
    public String getEncryptPassword(String userPassword);


    /**
     * 用户登录
     * @param userAccount   用户账号
     * @param userPassword  用户密码
     * @param request       请求对象
     * @return  脱敏后的用户信息
     */
    public LoginUserVO userLogin(String userAccount, String userPassword,HttpServletRequest request);

    /**
     * 获取当前登录用户
     * @param request   请求对象 
     * @return  当前登录用户
     */
    public User getLoginUser(HttpServletRequest request);

    /**
     * 用户注销
     * @param request   请求对象
     * @return  是否注销成功
     */
    public boolean  userLogout(HttpServletRequest request);

    /**
     *  获取登录的脱敏后的用户信息
     * @param user  用户信息
     * @return  
     */
    public LoginUserVO getLoginUserVO(User user);


    /**
     * 获取查询条件
     * @param userQueryRequest 
     * @return 查询条件
     */
    public QueryWrapper getQueryWrapper(UserQueryRequest userQueryRequest);

    /**
     * 获取脱敏后的用户信息列表
     * @param userList
     * @return
     */
    public List<UserVO> getUserVOList(List<User> userList);

    /**
     * 获取脱敏后的用户信息
     * @param user
     * @return
     */
    UserVO getUserVO(User user);

}
