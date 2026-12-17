package com.coworkhub.business.service;

import com.coworkhub.presentation.dto.LoginRequest;
import com.coworkhub.presentation.dto.LoginResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);
}
