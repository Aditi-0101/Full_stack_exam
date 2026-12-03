package com.syncroom.service;

import com.syncroom.domain.entity.User;
import com.syncroom.domain.enums.PlatformRole;
import com.syncroom.dto.auth.AuthResponse;
import com.syncroom.dto.auth.LoginRequest;
import com.syncroom.dto.auth.RegisterRequest;
import com.syncroom.dto.auth.UserSummaryDto;
import com.syncroom.exception.ConflictException;
import com.syncroom.repository.UserRepository;
import com.syncroom.security.JwtService;
import com.syncroom.security.UserPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final DtoMapper dtoMapper;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService,
        DtoMapper dtoMapper
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.dtoMapper = dtoMapper;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByUsernameIgnoreCase(req.username().trim())) {
            throw new ConflictException("Username is already taken");
        }
        if (userRepository.existsByEmailIgnoreCase(req.email().trim())) {
            throw new ConflictException("Email is already registered");
        }

        User user = new User();
        user.setUsername(req.username().trim());
        user.setEmail(req.email().trim().toLowerCase());
        user.setDisplayName(req.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setPlatformRole(PlatformRole.USER);
        user.setEnabled(true);

        User saved = userRepository.save(user);
        UserPrincipal principal = new UserPrincipal(saved);
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, dtoMapper.toUserSummary(saved));
    }

    public AuthResponse login(LoginRequest req) {
        Authentication auth = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(req.usernameOrEmail().trim(), req.password())
        );
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        User user = userRepository.findById(principal.getId()).orElseThrow();
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, dtoMapper.toUserSummary(user));
    }

    public UserSummaryDto getCurrentUser(Long userId) {
        User user = userRepository.findById(userId).orElseThrow();
        return dtoMapper.toUserSummary(user);
    }
}
