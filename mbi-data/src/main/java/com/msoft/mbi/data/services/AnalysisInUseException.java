package com.msoft.mbi.data.services;

public class AnalysisInUseException extends RuntimeException {
    public AnalysisInUseException() { super("Analysis is referenced by other records"); }
}
