package com.msoft.mbi.data.security;

import java.util.Objects;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

public final class Versions {
    private Versions() { }
    /** Legacy clients may omit a version; Hibernate still checks transaction-level races. */
    public static void requireCurrent(Long expected, Long actual) {
        if (expected != null && expected < 0) throw new IllegalArgumentException("Invalid resource version");
        if (expected != null && !Objects.equals(expected, actual))
            throw new ObjectOptimisticLockingFailureException("Resource", "stale version");
    }
}
