package com.msoft.mbi.data.security;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {
    private PasswordPolicy() { }
    public static void validate(String password) {
        if (password == null) {
            throw new IllegalArgumentException("A password is required");
        }
        int characters = password.codePointCount(0, password.length());
        int bytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (characters < 12 || bytes > 72) {
            throw new IllegalArgumentException("Passwords must contain at least 12 characters and at most 72 UTF-8 bytes"
                    + " (got " + characters + " characters, " + bytes + " UTF-8 bytes)");
        }
    }
}
