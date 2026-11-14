package com.wc.ai_passage_creator.model.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class UserLoginRequest implements Serializable {
    private String userAccount;
    private String userPassword;
}
