package com.showpass.service;

import com.showpass.dto.request.LoginRequest;
import com.showpass.dto.response.LoginResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);
}