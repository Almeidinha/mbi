package com.msoft.mbi.cube.limits;

public class ReportLimitException extends RuntimeException {
    private final String code;
    public ReportLimitException(String code) {
        super("Report exceeded its configured resource limit");
        this.code = code;
    }
    public String getCode() { return code; }
}
