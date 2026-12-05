package com.tamdao.service.impl;

import com.tamdao.configurations.JwtProvider;
import com.tamdao.domain.StoreStatus;
import com.tamdao.domain.UserRole;
import com.tamdao.exception.BusinessException;
import com.tamdao.exception.ErrorCode;
import com.tamdao.modal.Store;
import com.tamdao.modal.User;
import com.tamdao.repository.PasswordResetTokenRepository;
import com.tamdao.repository.UserRepository;
import com.tamdao.service.EmailService;
import com.tamdao.service.GoogleIdentity;
import com.tamdao.service.GoogleIdentityVerifier;
import com.tamdao.service.RedisTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceGoogleLoginTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtProvider jwtProvider;
    @Mock
    private CustomUserImplementation customUserImplementation;
    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock
    private EmailService emailService;
    @Mock
    private RedisTokenService redisTokenService;
    @Mock
    private GoogleIdentityVerifier googleIdentityVerifier;
    @Mock
    private com.tamdao.service.AuthorizationMutationService authorizationMutationService;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(
                userRepository,
                passwordEncoder,
                jwtProvider,
                customUserImplementation,
                passwordResetTokenRepository,
                emailService,
                redisTokenService,
                googleIdentityVerifier,
                authorizationMutationService
        );
    }

    @Test
    void loginWithGoogle_shouldAuthenticateUserAlreadyLinkedBySubject() {
        User user = user("existing@example.com", "google-subject", UserRole.ROLE_STORE_MANAGER);
        when(googleIdentityVerifier.verify("credential"))
                .thenReturn(identity("google-subject", "different@example.com", false, null));
        when(userRepository.findByGoogleSubject("google-subject")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        stubTokenGeneration();

        var response = authService.loginWithGoogle("credential");

        assertThat(response.getAccessToken()).isEqualTo("access-token");
        assertThat(response.getUser().getEmail()).isEqualTo("existing@example.com");
        verify(userRepository).findByGoogleSubject("google-subject");
        verify(userRepository, never()).findByEmail(anyString());
        verify(redisTokenService).saveRefreshToken(anyLong(), anyString(), anyString(), anyLong());
    }

    @Test
    void loginWithGoogle_shouldLinkExistingGmailUserOnFirstLogin() {
        User user = user("owner@gmail.com", null, UserRole.ROLE_STORE_ADMIN);
        when(googleIdentityVerifier.verify("credential"))
                .thenReturn(identity("new-subject", "OWNER@GMAIL.COM", true, null));
        when(userRepository.findByGoogleSubject("new-subject")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("owner@gmail.com")).thenReturn(user);
        when(userRepository.save(user)).thenReturn(user);
        stubTokenGeneration();

        authService.loginWithGoogle("credential");

        assertThat(user.getGoogleSubject()).isEqualTo("new-subject");
        verify(userRepository).save(user);
    }

    @Test
    void loginWithGoogle_shouldLinkExistingWorkspaceUserOnFirstLogin() {
        User user = user("employee@company.example", null, UserRole.ROLE_BRANCH_MANAGER);
        when(googleIdentityVerifier.verify("credential"))
                .thenReturn(identity("workspace-subject", "employee@company.example", true, "company.example"));
        when(userRepository.findByGoogleSubject("workspace-subject")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("employee@company.example")).thenReturn(user);
        when(userRepository.save(user)).thenReturn(user);
        stubTokenGeneration();

        authService.loginWithGoogle("credential");

        assertThat(user.getGoogleSubject()).isEqualTo("workspace-subject");
        verify(userRepository).save(user);
    }

    @Test
    void loginWithGoogle_shouldRejectUntrustedEmailBeforeLinking() {
        User user = user("employee@external.example", null, UserRole.ROLE_BRANCH_MANAGER);
        when(googleIdentityVerifier.verify("credential"))
                .thenReturn(identity("untrusted-subject", "employee@external.example", true, null));
        when(userRepository.findByGoogleSubject("untrusted-subject")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("employee@external.example")).thenReturn(user);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> authService.loginWithGoogle("credential")
        );

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED);
        assertThat(user.getGoogleSubject()).isNull();
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginWithGoogle_shouldRejectUnknownGoogleAccount() {
        when(googleIdentityVerifier.verify("credential"))
                .thenReturn(identity("unknown-subject", "unknown@gmail.com", true, null));
        when(userRepository.findByGoogleSubject("unknown-subject")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("unknown@gmail.com")).thenReturn(null);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> authService.loginWithGoogle("credential")
        );

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginWithGoogle_shouldRejectWhenExistingEmailHasDifferentSubject() {
        User user = user("owner@gmail.com", "old-subject", UserRole.ROLE_STORE_ADMIN);
        when(googleIdentityVerifier.verify("credential"))
                .thenReturn(identity("new-subject", "owner@gmail.com", true, null));
        when(userRepository.findByGoogleSubject("new-subject")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("owner@gmail.com")).thenReturn(user);

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> authService.loginWithGoogle("credential")
        );

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED);
        assertThat(user.getGoogleSubject()).isEqualTo("old-subject");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginWithGoogle_shouldRejectUserFromInactiveStore() {
        User user = user("owner@gmail.com", "linked-subject", UserRole.ROLE_STORE_MANAGER);
        Store store = new Store();
        store.setStatus(StoreStatus.BLOCKED);
        user.setStore(store);
        when(googleIdentityVerifier.verify("credential"))
                .thenReturn(identity("linked-subject", "owner@gmail.com", true, null));
        when(userRepository.findByGoogleSubject("linked-subject")).thenReturn(Optional.of(user));

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> authService.loginWithGoogle("credential")
        );

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED);
        verify(jwtProvider, never()).generateToken(any());
        verify(redisTokenService, never()).saveRefreshToken(anyLong(), anyString(), anyString(), anyLong());
    }

    private static GoogleIdentity identity(String subject, String email, boolean emailVerified, String hostedDomain) {
        return new GoogleIdentity(subject, email, emailVerified, hostedDomain);
    }

    private void stubTokenGeneration() {
        when(jwtProvider.generateToken(any())).thenReturn("access-token");
        when(jwtProvider.getRefreshTokenExpirationMs()).thenReturn(3600000L);
    }

    private static User user(String email, String googleSubject, UserRole role) {
        User user = new User();
        user.setId(7L);
        user.setEmail(email);
        user.setFullName("Test User");
        user.setRole(role);
        user.setGoogleSubject(googleSubject);
        user.setDeleted(false);
        return user;
    }
}
