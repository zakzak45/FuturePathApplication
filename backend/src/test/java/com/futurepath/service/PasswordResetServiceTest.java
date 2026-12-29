package com.futurepath.service;

import com.futurepath.repository.AuthSessionRepository;
import com.futurepath.repository.PasswordResetTokenRepository;
import com.futurepath.repository.StudentRepository;
import com.futurepath.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private AuthSessionRepository sessionRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private PasswordResetService passwordResetService;

    @BeforeEach
    void setUp() {
        // Email and SMS services are not reached on the unknown-account paths under test.
        passwordResetService = new PasswordResetService(
                userRepository,
                studentRepository,
                tokenRepository,
                sessionRepository,
                passwordEncoder,
                null,
                null);
    }

    @Test
    void doesNotRevealWhetherAnEmailExistsAndSendsNoEmailForUnknownAccounts() {
        when(userRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

        passwordResetService.requestPasswordReset("unknown@example.com");

        verify(tokenRepository, never()).save(any());
        verify(tokenRepository, never()).deleteAllByUserId(any());
    }

    @Test
    void doesNotSendAnSmsCodeForUnknownPhoneNumbers() {
        when(studentRepository.findByPhoneNumber("0821234567")).thenReturn(Optional.empty());

        passwordResetService.requestSmsPasswordReset("0821234567");

        verify(tokenRepository, never()).save(any());
        verify(tokenRepository, never()).deleteAllByUserId(any());
    }
}
