package com.coworkhub.presentation.controller;

import com.coworkhub.business.service.AuthService;
import com.coworkhub.config.StandardErrors;
import com.coworkhub.presentation.dto.LoginRequest;
import com.coworkhub.presentation.dto.LoginResponse;
import com.coworkhub.presentation.dto.ProfileResponse;
import com.coworkhub.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticación", description = "Inicio de sesión con JWT (RF-11) y perfil del usuario (RF-14)")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "Inicia sesión y devuelve un JWT que vence en 60 minutos (público)")
    @ApiResponse(responseCode = "200", description = "Token emitido")
    @ApiResponse(responseCode = "400", description = "Datos faltantes")
    @ApiResponse(responseCode = "401", description = "Usuario o contraseña incorrectos")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/perfil")
    @Operation(summary = "Usuario, rol y miembroId del token")
    @SecurityRequirement(name = "bearerAuth")
    @StandardErrors
    public ProfileResponse profile(Authentication authentication) {
        String role = authentication.getAuthorities().stream()
                .map(a -> a.getAuthority().replace("ROLE_", ""))
                .findFirst().orElse(null);
        return new ProfileResponse(CurrentUser.username(authentication), role,
                CurrentUser.memberId(authentication).orElse(null));
    }
}
