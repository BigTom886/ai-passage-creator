package com.wc.ai_passage_creator.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mybatisflex.core.paginate.Page;
import com.wc.ai_passage_creator.aop.AuthCheck;
import com.wc.ai_passage_creator.common.BaseResponse;
import com.wc.ai_passage_creator.common.DeleteRequest;
import com.wc.ai_passage_creator.common.PageRequest;
import com.wc.ai_passage_creator.common.ResultUtils;
import com.wc.ai_passage_creator.constant.UserConstant;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.model.dto.UserCreateRequest;
import com.wc.ai_passage_creator.model.dto.UserLoginRequest;
import com.wc.ai_passage_creator.model.dto.UserQueryRequest;
import com.wc.ai_passage_creator.model.dto.UserRegisterRequest;
import com.wc.ai_passage_creator.model.dto.UserUpdateRequest;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.vo.LoginUserVO;
import com.wc.ai_passage_creator.model.vo.UserVO;
import com.wc.ai_passage_creator.service.impl.UserService;

import cn.hutool.core.bean.BeanUtil;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

@RestController 
@RequestMapping ("/user")
@Slf4j 
public class UserController {

    @Resource 
    private UserService userService;

    /**
     * 用户注册
     */
    @Operation(summary = "用户注册", description = "用户注册，成功后返回新用户 id")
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
    @Operation(summary = "用户登录", description = "账号密码登录，成功后返回脱敏的登录用户信息")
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
     * 获取当前登录的用户信息（已脱敏）
     */
    @Operation(summary = "获取当前登录用户", description = "获取当前登录的用户信息（已脱敏），未登录返回 40100")
    @GetMapping ("get/login")
    public BaseResponse<LoginUserVO> getLoginUser(HttpServletRequest request)
    {
        User loginUser=userService.getLoginUser(request);
        return ResultUtils.success(userService.getLoginUserVO(loginUser));
    }

    /**
     * 用户注销
     */
    @Operation(summary = "用户注销", description = "退出登录，清除服务端会话")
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
    @Operation(summary = "创建用户", description = "管理员创建用户，默认密码 12345678，返回新用户 id")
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
    @Operation(summary = "删除用户", description = "管理员按 id 删除用户（逻辑删除）")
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
        log.info("delete user id:{} result:{}",userDeleteRequest.getId(),result);
        return ResultUtils.success(result);
    }
    
    /**
     * 分页获取用户封装的列表（仅管理员可操作）
    */
    @Operation(summary = "分页查询用户列表", description = "管理员分页查询用户列表，支持按账号、昵称、简介模糊搜索，按角色精确匹配")
    @PostMapping ("/list/page/vo")
    @AuthCheck (mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<UserVO>> listUserVOByPage(@RequestBody UserQueryRequest userQueryRequest)
    {
        ThrowUtils.throwIf(userQueryRequest==null, ErrorCode.PARAMS_ERROR);
        long pageNum=userQueryRequest.getPageNum();
        long pageSize=userQueryRequest.getPageSize();
        Page<User> userPage=userService.page(Page.of(pageNum,pageSize),userService.getQueryWrapper(userQueryRequest));

        //数据脱敏
        Page<UserVO> userVOPage=new Page<>(pageNum,pageSize,userPage.getTotalRow());
        List<UserVO> userVOList=userService.getUserVOList(userPage.getRecords());
        userVOPage.setRecords(userVOList); // 设置脱敏后的用户列表
        return ResultUtils.success(userVOPage);

    }

    /**
     * 更新用户（仅管理员可操作）
     */
    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateUser(@RequestBody UserUpdateRequest userUpdateRequest) {
        if (userUpdateRequest == null || userUpdateRequest.getId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = new User();
        BeanUtil.copyProperties(userUpdateRequest, user);
        boolean result = userService.updateById(user);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

}
