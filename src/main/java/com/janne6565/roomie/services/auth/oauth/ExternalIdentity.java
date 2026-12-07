package com.janne6565.roomie.services.auth.oauth;

/** Who the provider says signed in. The email is only trusted for linking when verified. */
public record ExternalIdentity(String provider, String subject, String email, boolean emailVerified, String name) {}
