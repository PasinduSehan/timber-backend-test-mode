package com.timber_backend.timbermanagement.dto;

import lombok.Data;

@Data
public class AuthRequest {
    private String username;
    private String password;
}