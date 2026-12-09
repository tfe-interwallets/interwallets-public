package com.interwallets.integration.domain;

/** Authentication mechanism used to call a provider. */
public enum AuthMode {
    OAUTH2,
    API_KEY,
    HMAC
}
