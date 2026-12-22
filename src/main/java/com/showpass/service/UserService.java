package com.showpass.service;

import com.showpass.dto.request.UserRequest;
import com.showpass.dto.response.UserResponse;

public interface UserService {

    UserResponse registerUser(UserRequest request);
}