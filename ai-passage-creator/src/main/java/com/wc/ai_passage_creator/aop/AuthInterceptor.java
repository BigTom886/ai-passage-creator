package com.wc.ai_passage_creator.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.wc.ai_passage_creator.exception.BusinessException;
import com.wc.ai_passage_creator.exception.ErrorCode;
import com.wc.ai_passage_creator.model.entity.User;
import com.wc.ai_passage_creator.model.enums.UserRoleEnum;
import com.wc.ai_passage_creator.service.impl.UserService;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;

@Aspect 
@Component
public class AuthInterceptor 
{

    @Resource 
    private UserService userService;
    
    @Around("@annotation(authCheck)")
    public Object doInterceptor(ProceedingJoinPoint joinPoint,AuthCheck authCheck) throws Throwable
    {
        //1.拿取注解中的角色
        String mustRole=authCheck.mustRole();
        UserRoleEnum mustRoleEnum=UserRoleEnum.getEnumByValue(mustRole);
        //注解中不需要权限，直接放行
        if(mustRoleEnum==null)
        {
            return joinPoint.proceed();
        }

        //取出当前线程绑定的请求上下文
        RequestAttributes requestAttributes=RequestContextHolder.currentRequestAttributes();
        //向下转型并取出 HttpServletRequest
        HttpServletRequest request=((ServletRequestAttributes)requestAttributes).getRequest();

        //2.获取当前登录用户
        User loginUser=userService.getLoginUser(request);
        UserRoleEnum userRoleEnum=UserRoleEnum.getEnumByValue(loginUser.getUserRole());
        //3.校验角色：注解要求的角色必须与当前用户角色一致
        // 注意：这里比较的必须是枚举值，不能拿枚举去 equals(String)，否则永远为 false，鉴权会全部失效
        if(!mustRoleEnum.equals(userRoleEnum))
        {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }

        //通过权限，放行
        return joinPoint.proceed();
    }
}
