package com.tamdao.service;

import com.tamdao.exception.BusinessException;
import com.tamdao.exception.ErrorCode;
import com.tamdao.service.impl.GoogleIdentityVerifierImpl;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GoogleIdentityVerifierTest {

    @Test
    void verify_shouldRejectBlankCredentialBeforeProviderCall() {
        GoogleIdentityVerifier verifier = new GoogleIdentityVerifierImpl("");

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> verifier.verify("   ")
        );

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST);
    }

    @Test
    void verify_shouldFailClosedWhenClientIdIsMissing() {
        GoogleIdentityVerifier verifier = new GoogleIdentityVerifierImpl("");

        BusinessException exception = assertThrows(
                BusinessException.class,
                () -> verifier.verify("encoded-google-id-token")
        );

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED);
    }
}
