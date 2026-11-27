package com.wc.ai_passage_creator.constant;

public interface UserConstant {
    /**
     * 用户登录态键
     */
    String USER_LOGIN_STATE = "user_login";
  
    /**
     * 默认角色
     */
    String DEFAULT_ROLE = "user";
  
    /**
     * 管理员角色
     */
    String ADMIN_ROLE = "admin";

    /**
     * VIP 角色
     */
    String VIP_ROLE="vip";

    /**
     * 是否为不受创作限制的角色（会员或管理员）
     */
    static boolean isVipOrAdmin(String userRole) {
        return VIP_ROLE.equals(userRole) || ADMIN_ROLE.equals(userRole);
    }
}
