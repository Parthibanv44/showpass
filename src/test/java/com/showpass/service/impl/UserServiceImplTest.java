package com.showpass.service.impl;

import com.showpass.dto.request.UserRequest;
import com.showpass.dto.response.UserResponse;
import com.showpass.exception.DuplicateEmailException;
import com.showpass.model.User;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserServiceImpl userService;

    private UserRequest request;

    @BeforeEach
    void setUp() {
        request = new UserRequest();
        request.setName("Parthiban");
        request.setEmail("Parthiban@Example.com");
        request.setPassword("ShowPass@123");
    }

    @Test
    void registerUser_shouldRegisterSuccessfully() {

        when(userRepository.existsByEmail("parthiban@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("ShowPass@123"))
                .thenReturn("$2a$10$hashedPassword");

        User savedUser = new User();
        savedUser.setId("user123");
        savedUser.setName("Parthiban");
        savedUser.setEmail("parthiban@example.com");
        savedUser.setPassword("$2a$10$hashedPassword");
        savedUser.setRole(UserRole.CUSTOMER);
        savedUser.setActive(true);

        when(userRepository.save(any(User.class)))
                .thenReturn(savedUser);

        UserResponse response = userService.registerUser(request);

        assertNotNull(response);
        assertEquals("user123", response.getId());
        assertEquals("Parthiban", response.getName());
        assertEquals("parthiban@example.com", response.getEmail());
        assertEquals(UserRole.CUSTOMER, response.getRole());
        assertTrue(response.isActive());

        verify(userRepository).save(any(User.class));
        verify(passwordEncoder).encode("ShowPass@123");
    }

    @Test
    void registerUser_shouldThrowExceptionWhenEmailAlreadyExists() {

        when(userRepository.existsByEmail("parthiban@example.com"))
                .thenReturn(true);

        DuplicateEmailException exception = assertThrows(
                DuplicateEmailException.class,
                () -> userService.registerUser(request)
        );

        assertEquals(
                "Email is already registered",
                exception.getMessage()
        );

        verify(userRepository, never()).save(any(User.class));

        verify(passwordEncoder, never()).encode(anyString());
    }

    @Test
    void registerUser_shouldNormalizeEmailToLowercase() {

        when(userRepository.existsByEmail("parthiban@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("ShowPass@123"))
                .thenReturn("encodedPassword");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId("user123");
                    return user;
                });

        UserResponse response = userService.registerUser(request);

        assertEquals("parthiban@example.com", response.getEmail());

        verify(userRepository).existsByEmail("parthiban@example.com");
    }

    @Test
    void registerUser_shouldEncodePasswordBeforeSaving() {

        when(userRepository.existsByEmail("parthiban@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("ShowPass@123"))
                .thenReturn("encodedPassword");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId("user123");
                    return user;
                });

        userService.registerUser(request);

        verify(passwordEncoder).encode("ShowPass@123");

        verify(userRepository).save(argThat(user ->
                user.getPassword().equals("encodedPassword")
        ));
    }

    @Test
    void registerUser_shouldAssignCustomerRoleByDefault() {

        when(userRepository.existsByEmail("parthiban@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("ShowPass@123"))
                .thenReturn("encodedPassword");

        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId("user123");
                    return user;
                });

        UserResponse response = userService.registerUser(request);

        assertEquals(UserRole.CUSTOMER, response.getRole());

        verify(userRepository).save(argThat(user ->
                user.getRole() == UserRole.CUSTOMER
        ));
    }

    @Test
    void registerUser_shouldThrowDuplicateEmailWhenMongoUniqueIndexViolationOccurs() {

        when(userRepository.existsByEmail("parthiban@example.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("ShowPass@123"))
                .thenReturn("encodedPassword");

        when(userRepository.save(any(User.class)))
                .thenThrow(new DuplicateKeyException("Duplicate email"));

        DuplicateEmailException exception = assertThrows(
                DuplicateEmailException.class,
                () -> userService.registerUser(request)
        );

        assertEquals(
                "Email is already registered",
                exception.getMessage()
        );

        verify(userRepository).save(any(User.class));
    }
}