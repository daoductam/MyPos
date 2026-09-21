package com.tamdao.service.impl;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.tamdao.exception.BusinessException;
import com.tamdao.exception.ErrorCode;
import com.tamdao.service.GoogleIdentity;
import com.tamdao.service.GoogleIdentityVerifier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;

@Service
@Slf4j
public class GoogleIdentityVerifierImpl implements GoogleIdentityVerifier {

    private final String clientId;
    private volatile GoogleIdTokenVerifier verifier;

    public GoogleIdentityVerifierImpl(
            @Value("${app.google.client-id:}") String clientId) {
        this.clientId = clientId == null ? "" : clientId.trim();
        if (this.clientId.isBlank()) {
            log.warn("Google login is disabled because app.google.client-id is not configured");
        }
    }

    @Override
    public GoogleIdentity verify(String credential) {
        if (credential == null || credential.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Google credential is required");
        }

        GoogleIdTokenVerifier tokenVerifier = getVerifier();
        if (tokenVerifier == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "Google login is not configured");
        }

        try {
            GoogleIdToken idToken = tokenVerifier.verify(credential.trim());
            if (idToken == null) {
                throw invalidGoogleIdentity();
            }

            GoogleIdToken.Payload payload = idToken.getPayload();
            String subject = payload.getSubject();
            String email = payload.getEmail();
            Boolean emailVerified = payload.getEmailVerified();

            if (subject == null || subject.isBlank()
                    || email == null || email.isBlank()
                    || !Boolean.TRUE.equals(emailVerified)) {
                throw invalidGoogleIdentity();
            }

            String hostedDomain = payload.getHostedDomain();
            return new GoogleIdentity(
                    subject,
                    email.trim().toLowerCase(Locale.ROOT),
                    true,
                    hostedDomain == null || hostedDomain.isBlank() ? null : hostedDomain.trim().toLowerCase(Locale.ROOT)
            );
        } catch (BusinessException exception) {
            throw exception;
        } catch (GeneralSecurityException | IOException exception) {
            log.warn("Google ID token verification failed: {}", exception.getClass().getSimpleName());
            throw invalidGoogleIdentity();
        }
    }

    private GoogleIdTokenVerifier getVerifier() {
        if (clientId.isBlank()) {
            return null;
        }

        GoogleIdTokenVerifier currentVerifier = verifier;
        if (currentVerifier == null) {
            synchronized (this) {
                currentVerifier = verifier;
                if (currentVerifier == null) {
                    try {
                        currentVerifier = new GoogleIdTokenVerifier.Builder(
                                GoogleNetHttpTransport.newTrustedTransport(),
                                GsonFactory.getDefaultInstance())
                                .setIssuers(Arrays.asList("accounts.google.com", "https://accounts.google.com"))
                                .setAudience(Collections.singletonList(clientId))
                                .build();
                        verifier = currentVerifier;
                    } catch (GeneralSecurityException | IOException exception) {
                        log.error("Unable to initialize Google ID token verifier: {}",
                                exception.getClass().getSimpleName());
                        throw invalidGoogleIdentity();
                    }
                }
            }
        }
        return currentVerifier;
    }

    private BusinessException invalidGoogleIdentity() {
        return new BusinessException(ErrorCode.UNAUTHENTICATED, "Invalid Google credential");
    }
}
