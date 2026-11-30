package com.jiazheng.homeservice.service;

import com.jiazheng.homeservice.dto.LoginRequest;
import com.jiazheng.homeservice.dto.LoginResponse;
import com.jiazheng.homeservice.dto.RegisterRequest;
import com.jiazheng.homeservice.dto.RegisterResponse;

/**
 * API 注册 / 登录业务。
 */
public interface AuthService {

    RegisterResponse register(RegisterRequest request);

    LoginResponse login(LoginRequest request);
}
