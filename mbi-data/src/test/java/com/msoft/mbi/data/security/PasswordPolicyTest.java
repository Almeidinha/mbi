package com.msoft.mbi.data.security;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class PasswordPolicyTest {
    @Test void rejectsMissingShortAndBcryptTruncatedPasswords() {
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate("password"));
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate("a".repeat(73)));
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate("é".repeat(37)));
        assertDoesNotThrow(() -> PasswordPolicy.validate("a sufficiently long passphrase"));
    }
}
