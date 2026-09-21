package com.tamdao.service;

public record GoogleIdentity(
        String subject,
        String email,
        boolean emailVerified,
        String hostedDomain
) {
}
