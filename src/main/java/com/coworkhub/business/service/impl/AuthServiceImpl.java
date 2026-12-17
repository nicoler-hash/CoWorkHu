package com.coworkhub.business.service.impl;

import com.coworkhub.business.exception.AuthenticationFailedException;
import com.coworkhub.business.service.AuthService;
import com.coworkhub.persistence.entity.UserAccount;
import com.coworkhub.persistence.repository.MemberRepository;
import com.coworkhub.persistence.repository.UserAccountRepository;
import com.coworkhub.presentation.dto.LoginRequest;
import com.coworkhub.presentation.dto.LoginResponse;
import com.coworkhub.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserAccountRepository userAccountRepository;
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthServiceImpl(UserAccountRepository userAccountRepository, MemberRepository memberRepository,
                           PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userAccountRepository = userAccountRepository;
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        UserAccount account = userAccountRepository.findByUsername(request.username())
                .filter(a -> passwordEncoder.matches(request.password(), a.getPassword()))
                .orElseThrow(() -> new AuthenticationFailedException("Usuario o contraseña incorrectos"));
        Long memberId = memberRepository.findByUserAccountId(account.getId())
                .map(member -> member.getId())
                .orElse(null);
        String token = jwtService.generate(account.getUsername(), account.getRole(), memberId);
        return new LoginResponse(token, "Bearer", jwtService.getExpirationSeconds());
    }
}
