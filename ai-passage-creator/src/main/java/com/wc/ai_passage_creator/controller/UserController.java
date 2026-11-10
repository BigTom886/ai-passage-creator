package com.wc.ai_passage_creator.controller;

import java.sql.ResultSet;

import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.wc.ai_passage_creator.aop.AuthCheck;
import com.wc.ai_passage_creator.common.BaseResponse;
import com.wc.ai_passage_creator.common.DeleteRequest;
import com.wc.ai_passage_creator.common.ResultUtils;
import com.wc.ai_passage_creator.constant.UserConstant;
import com.wc.ai_passage_creator.dto.UserCreateRequest;
import com.wc.ai_passage_creator.dto.UserLoginRequest;
import com.wc.ai_passage_creator.dto.UserRegisterRequest;
import com.wc.ai_passage_creator.entity.User;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.service.impl.UserService;
import com.wc.ai_passage_creator.vo.LoginUserVO;

import cn.hutool.core.bean.BeanUtil;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;

@RestController 
@RequestMapping ("/user")
public class UserController {

    @Resource 
    private UserService userService;

    /**
     * 用户注册
     */
    @PostMapping ("/register")
    public BaseResponse<Long> userRegister(@RequestBody UserRegisterRequest userRegisterRequest) 
    {
        ThrowUtils.throwIf(userRegisterRequest==null,ErrorCode.PARAMS_ERROR);
        String  userAccount=userRegisterRequest.getUserAccount();
        String  userPassword=userRegisterRequest.getUserPassword();
        String  checkPassword=userRegisterRequest.getCheckPassword();

        Long res=userService.userRegister(userAccount,userPassword,checkPassword);
        return ResultUtils.success(res);
    }

    /**
     * 用户登录
     */
    @PostMapping ("/login")
    public BaseResponse<LoginUserVO> userLogin(@RequestBody UserLoginRequest userLoginRequest,HttpServletRequest request)
    {
        ThrowUtils.throwIf(userLoginRequest==null,ErrorCode.PARAMS_ERROR);
        String userAccount=userLoginRequest.getUserAccount();
        String userPassword=userLoginRequest.getUserPassword();
        LoginUserVO loginUserVO=userService.userLogin(userAccount,userPassword,request);
        return ResultUtils.success(loginUserVO);
    }

    /**
     * 获取当前登录用户
     */
    @GetMapping ("get/login")
    public BaseResponse<LoginUserVO> getLoginUser(HttpServletRequest request)
    {
        User loginUser=userService.getLoginUser(request);
        return ResultUtils.success(userService.getLoginUserVO(loginUser));
    }

    /**
     * 用户注销
     */
    @PostMapping ("logout")
    public BaseResponse<Boolean> userLogout(HttpServletRequest request)
    {
        ThrowUtils.throwIf(request==null, ErrorCode.PARAMS_ERROR);
        boolean res=userService.userLogout(request);
        return ResultUtils.success(res);
    }

    /**
     * 创建用户(管理员可操作)
     */
    @PostMapping ("create")
    @AuthCheck(mustRole=UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> createUser(@RequestBody UserCreateRequest userCreateRequest)
    {
        ThrowUtils.throwIf(userCreateRequest==null, ErrorCode.PARAMS_ERROR);
        User user=new User();
        BeanUtil.copyProperties(userCreateRequest,user);
        //默认密码
        final String DEFAULT_PASSWORD="12345678";
        String encryptPassword=userService.getEncryptPassword(DEFAULT_PASSWORD);
        user.setUserPassword(encryptPassword);
        boolean result=userService.save(user);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return  ResultUtils.success(user.getId());
    }

    /**
     * 删除用户(管理员可操作)
     */
    @PostMapping("delete")
    @AuthCheck(mustRole=UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> deleteUser(@RequestBody DeleteRequest userDeleteRequest)
    {
        ThrowUtils.throwIf(userDeleteRequest==null, ErrorCode.PARAMS_ERROR);
        if(userDeleteRequest==null ||userDeleteRequest.getId()<=0)
        {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        boolean result=userService.removeById(userDeleteRequest.getId());
        return ResultUtils.success(result);
    }
}
