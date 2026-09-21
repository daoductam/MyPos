package com.tamdao.service;

public interface GoogleIdentityVerifier {

    GoogleIdentity verify(String credential);
}
