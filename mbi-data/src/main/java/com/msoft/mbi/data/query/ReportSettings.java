package com.msoft.mbi.data.query;

import com.msoft.mbi.cube.limits.ReportBudget;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "mbi.reporting")
@Getter
@Setter
public class ReportSettings {
    private long maxRows = 10_000;
    private long maxDimensions = 20_000;
    private long maxMetricCells = 100_000;
    private long maxOutputCells = 200_000;
    private long maxOutputCharacters = 5_000_000;
    private int maxValueCharacters = 16_384;
    private long processingTimeoutMillis = 30_000;
    private int maxConcurrentReports = 4;
    private int fetchSize = 256;
    public ReportBudget.Limits limits() {
        if (maxConcurrentReports < 1 || fetchSize < 1 || fetchSize > 10_000)
            throw new IllegalArgumentException("Invalid report concurrency/fetch size");
        return new ReportBudget.Limits(maxRows,maxDimensions,maxMetricCells,maxOutputCells,
                maxOutputCharacters,maxValueCharacters,processingTimeoutMillis);
    }
}
