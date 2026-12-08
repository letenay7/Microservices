package org.example.auth.service;

import org.example.auth.dto.LoginRequestDTO;
import org.example.auth.dto.RegisterRequestDTO;
import org.example.auth.dto.ResetPasswordDTO;
import org.example.auth.entity.User;
import org.example.auth.exception.LastAdminException;
import org.example.auth.exception.PasswordModificationException;
import org.example.auth.exception.UserAlreadyExistsException;
import org.example.auth.repository.UserRepository;
import org.example.auth.security.AccessRole;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;

@Service
public class UserService {
    private static final String DUMMY_PASSWORD_HASH =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
    }

    public User createUser(RegisterRequestDTO registerRequestDTO) {
        String username = registerRequestDTO.username();
        if (userRepository.existsByUsername(username)) {
            throw new UserAlreadyExistsException("User with username " + username + " already exists");
        }
        User user = new User();
        user.setEmail(registerRequestDTO.email());
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(registerRequestDTO.password()));
        user.setDateOfBirth(registerRequestDTO.dateOfBirth());

        // set default role AccessRole.USER
        user.setRoles(EnumSet.of(AccessRole.USER));
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new UserAlreadyExistsException("User with username " + username + " already exists");
        }
    }

    public User getUserByUsername(String username) {
      return userRepository.findByUsername(username)
              .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));
    }

    public User login(LoginRequestDTO loginRequestDTO) {
        String username = loginRequestDTO.username();
        User user = userRepository.findByUsernameOrEmail(username).orElse(null);
        if (user == null) {
            passwordEncoder.matches(loginRequestDTO.password(), DUMMY_PASSWORD_HASH);
            throw new BadCredentialsException("Invalid username or password");
        }
        if (!passwordEncoder.matches(loginRequestDTO.password(), user.getPassword())) {
            throw new BadCredentialsException("Invalid username or password");
        }
        return user;
    }

    @Transactional
    public User changePassword(String username, ResetPasswordDTO dto) {
        User user = getUserByUsername(username);

        // matches(rawPassword, encodedPassword): raw first, stored hash second
        if (!passwordEncoder.matches(dto.currentPassword(), user.getPassword())) {
            throw new PasswordModificationException("Current password is incorrect");
        }
        if (passwordEncoder.matches(dto.newPassword(), user.getPassword())) {
            throw new PasswordModificationException(
                    "New password cannot be the same as the old password");
        }
        user.setPassword(passwordEncoder.encode(dto.newPassword()));
         User saved = userRepository.save(user);
         refreshTokenService.revokeAllTokens(username);
         return saved;
    }

    @Transactional
    public User promoteToAdmin(String username) {
        User user = getUserByUsername(username);
        if (!user.addRole(AccessRole.ADMIN)) {
            return user;
        }
        return userRepository.save(user);
    }

    @Transactional
    public User demoteFromAdmin(String username) {
        List<User> users = userRepository.findAllForUpdate();
        User target = users.stream()
                .filter(user -> user.getUsername().equals(username))
                .findFirst()
                .orElseThrow(() -> new BadCredentialsException(
                        "Invalid username or password"));

        if (!target.getRoles().contains(AccessRole.ADMIN)) {
            return target;
        }
        long adminCount = users.stream()
                .filter(user -> user.getRoles().contains(AccessRole.ADMIN)).count();
        if (adminCount <= 1) {
            throw new LastAdminException("Cannot remove the last admin");
        }
        if (!target.removeRole(AccessRole.ADMIN)) {
            return target;
        }
        return userRepository.save(target);
    }
}
