package com.showpass.service.impl;

import com.showpass.dto.request.LoginRequest;
import com.showpass.dto.response.LoginResponse;
import com.showpass.exception.InvalidCredentialsException;
import com.showpass.model.User;
import com.showpass.repository.UserRepository;
import com.showpass.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthServiceImpl authService;

    private LoginRequest request;
    private User user;

    @BeforeEach
    void setUp() {
        request = new LoginRequest();
        request.setEmail("parthiban@example.com");
        request.setPassword("ShowPass@123");

        user = new User();
        user.setEmail("parthiban@example.com");
        user.setPassword("encodedPassword");
        user.setActive(true);

        ReflectionTestUtils.setField(authService, "expiration", 900000L);
    }

    @Test
    void login_shouldReturnTokenForValidCredentials() {
        when(userRepository.findByEmail("parthiban@example.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("ShowPass@123", "encodedPassword"))
                .thenReturn(true);

        when(jwtService.generateToken("parthiban@example.com"))
                .thenReturn("test.jwt.token");

        LoginResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("test.jwt.token", response.getAccessToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(900L, response.getExpiresIn());

        verify(jwtService).generateToken("parthiban@example.com");
    }

    @Test
    void login_shouldThrowExceptionWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("parthiban@example.com"))
                .thenReturn(Optional.empty());

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(request)
        );

        verifyNoInteractions(passwordEncoder, jwtService);
    }

    @Test
    void login_shouldThrowExceptionForIncorrectPassword() {
        when(userRepository.findByEmail("parthiban@example.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("ShowPass@123", "encodedPassword"))
                .thenReturn(false);

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(request)
        );

        verifyNoInteractions(jwtService);
    }

    @Test
    void login_shouldRejectInactiveUser() {
        user.setActive(false);

        when(userRepository.findByEmail("parthiban@example.com"))
                .thenReturn(Optional.of(user));

        assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(request)
        );

        verifyNoInteractions(jwtService);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void login_shouldNormalizeEmailBeforeSearching() {
        request.setEmail("  PARTHIBAN@EXAMPLE.COM  ");

        when(userRepository.findByEmail("parthiban@example.com"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("ShowPass@123", "encodedPassword"))
                .thenReturn(true);

        when(jwtService.generateToken("parthiban@example.com"))
                .thenReturn("test.jwt.token");

        LoginResponse response = authService.login(request);

        assertEquals("test.jwt.token", response.getAccessToken());

        verify(userRepository).findByEmail("parthiban@example.com");
    }
}