package com.wc.ai_passage_creator.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.wc.ai_passage_creator.constant.UserConstant;
import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.exception.ThrowUtils;
import com.wc.ai_passage_creator.mapper.UserMapper;
import com.wc.ai_passage_creator.model.dto.UserQueryRequest;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.UserRoleEnum;
import com.wc.ai_passage_creator.model.vo.LoginUserVO;
import com.wc.ai_passage_creator.model.vo.UserVO;
import com.wc.ai_passage_creator.service.UserService;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import jakarta.servlet.http.HttpServletRequest;


@Service 
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService{

    
    @Override
    public long userRegister(String userAccount, String userPassword, String checkPassword) 
    {
        
        //1.参数检验
        if(StrUtil.hasBlank(userAccount, userPassword, checkPassword))
        {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"参数为空");
        }
        if(userAccount.length()<4)
        {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"用户名长度小于4");
        }
        if(userPassword.length()<8)
        {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"密码长度小于8");
        }
        if(!userPassword.equals(checkPassword))
        {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"两次输入的密码不一致");
        }

        //2.查询用户是否已存在
        QueryWrapper queryWrapper=new QueryWrapper();
        queryWrapper.eq("userAccount",userAccount);
        long count=this.mapper.selectCountByQuery(queryWrapper);
        if(count>0)
        {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"账户重复");
        }

        //3.加密密码
        String encryptPassword=getEncryptPassword(userPassword); 

        //4.创建用户，插入数据库
        User user=new User();
        user.setUserAccount(userAccount);
        user.setUserPassword(encryptPassword);
        user.setUserName("无名");
        user.setUserRole(UserRoleEnum.USER.getValue());
        boolean saveResult=this.save(user);
        if(!saveResult)
        {
            throw new BusinessException(ErrorCode.OPERATION_ERROR,"注册失败，数据库错误");
        }
        
        return user.getId();
    }

    @Override
    public LoginUserVO userLogin(String userAccount, String userPassword, HttpServletRequest request)
    {
        //1.参数检验
        if(StrUtil.hasBlank(userAccount, userPassword))
        {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"参数为空");
        }

        //2.加密
        String encryptPassword=getEncryptPassword(userPassword);
        //3.查询用户是否存在
        QueryWrapper queryWrapper=new QueryWrapper();
        queryWrapper.eq("userAccount",userAccount);
        queryWrapper.eq("userPassword",encryptPassword);
        User user=this.mapper.selectOneByQuery(queryWrapper);
        if(user==null)
        {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"用户名不存在或密码错误");
        }

        //4.记录用户的登录态
        request.getSession().setAttribute(UserConstant.USER_LOGIN_STATE,user);
        
        //5.返回脱敏的用户信息
        return this.getLoginUserVO(user);
    }


    @Override
    public User getLoginUser(HttpServletRequest request)
    {
        // 先判断用户数是否登录
        Object userObj = request.getSession().getAttribute(UserConstant.USER_LOGIN_STATE);
        User currentUser=(User)userObj;
        if(currentUser==null || currentUser.getId()==null)
        {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        //从数据库查询当前用户信息（保证数据最新）
        long userId=currentUser.getId();
        currentUser=this.getById(userId);
        if(currentUser==null)
        {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        return currentUser;
    }


    @Override
    public String getEncryptPassword(String userPassword)
    {
       //盐值，混淆密码
       final String SALT="wc";
       return DigestUtils.md5DigestAsHex((userPassword + SALT).getBytes(StandardCharsets.UTF_8));
    }

    @Override
    // 用户登出
    public boolean userLogout(HttpServletRequest request)
    {
        
        Object userObj = request.getSession().getAttribute(UserConstant.USER_LOGIN_STATE);
        if(userObj==null)
        {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }

        request.getSession().removeAttribute(UserConstant.USER_LOGIN_STATE);
        return true;
    }

    // 获取脱敏用户信息
    @Override
    public LoginUserVO getLoginUserVO(User user)
    {
        if(user==null)
        {
            return null;
        }
        LoginUserVO loginUserVO=new LoginUserVO();
        // LoginUserVO 中没有 userPassword 字段，BeanUtils 只拷贝同名属性，密码不会被带出去
        BeanUtils.copyProperties(user,loginUserVO);
        return loginUserVO;
    }

    @Override
    public QueryWrapper getQueryWrapper(UserQueryRequest userQueryRequest)
    {
        ThrowUtils.throwIf(userQueryRequest==null, ErrorCode.PARAMS_ERROR,"参数为空");
        Long id=userQueryRequest.getId();
        String userAccount=userQueryRequest.getUserAccount();
        String userName=userQueryRequest.getUserName();
        String userProfile=userQueryRequest.getUserProfile();
        String userRole=userQueryRequest.getUserRole();
        String sortField=userQueryRequest.getSortField();
        String sortOrder=userQueryRequest.getSortOrder();
        return QueryWrapper.create()
                .eq("id",id)
                .like("userAccount",userAccount)
                .like("userName",userName)
                .like("userProfile",userProfile)
                .eq("userRole",userRole)
                .orderBy(sortField,"ascend".equals(sortOrder));
    }

    @Override
    public List<UserVO> getUserVOList(List<User> userList)
    {
        if(CollUtil.isEmpty(userList))
        {
            return new ArrayList<>();
        }
        return userList.stream().map(this::getUserVO).collect(Collectors.toList());
    }

    @Override
    public UserVO getUserVO(User user)
    {
        if(user==null)
        {
            return null;
        }
        UserVO userVO=new UserVO();
        BeanUtils.copyProperties(user,userVO);
        return userVO;
    }
    
}
