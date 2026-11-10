package com.wc.ai_passage_creator.dto;

import java.io.Serializable;

import lombok.Data;

@Data
public class UserRegisterRequest implements Serializable {
    private String userAccount;
    private String userPassword;
    private String checkPassword;
}
