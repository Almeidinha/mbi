package com.msoft.mbi.data.services;

import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.model.BIIndEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Child-only edits must also invalidate the aggregate version returned to analysis clients. */
@Component
@Transactional
@RequiredArgsConstructor
public class IndicatorRevision {
    private final AccessPolicy access;
    public BIIndEntity touch(int id) {
        BIIndEntity indicator = access.requireIndicator(id, true);
        indicator.setEditSequence(Math.incrementExact(indicator.getEditSequence()));
        return indicator;
    }
}
