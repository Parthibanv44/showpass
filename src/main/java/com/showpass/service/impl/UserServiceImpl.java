package com.showpass.service.impl;

import com.showpass.dto.request.UserRequest;
import com.showpass.dto.response.UserResponse;
import com.showpass.exception.DuplicateEmailException;
import com.showpass.model.User;
import com.showpass.model.enums.UserRole;
import com.showpass.repository.UserRepository;
import com.showpass.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.dao.DuplicateKeyException;

import java.util.Locale;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public UserResponse registerUser(UserRequest request) {

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException(
                    "Email is already registered");
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);

        User savedUser;

        try {
            savedUser = userRepository.save(user);
        } catch (DuplicateKeyException ex) {
            throw new DuplicateEmailException(
                    "Email is already registered"
            );
        }

        return new UserResponse(
                savedUser.getId(),
                savedUser.getName(),
                savedUser.getEmail(),
                savedUser.getRole(),
                savedUser.isActive(),
                savedUser.getCreatedAt()
        );
    }
}