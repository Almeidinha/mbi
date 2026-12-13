package com.msoft.mbi.data.api.dtos;

/** Result of attempting to open a JDBC connection with user-supplied settings. */
public record ConnectionTestResult(boolean success, String message) {
}
