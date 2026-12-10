package com.msoft.mbi.data.services;

import com.msoft.mbi.data.repositories.BIAnalysisFieldRepository;
import com.msoft.mbi.model.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.*;

/** Explicit IDs stay stable; null/zero IDs retain the API's automatic-allocation behavior. */
@Component
@RequiredArgsConstructor
public class AnalysisFieldIdentifiers {
    private final EntityManager entities;
    private final BIAnalysisFieldRepository fields;

    public void assignForNewIndicator(List<BIAnalysisFieldEntity> values) {
        Set<Integer> used = new HashSet<>();
        for (var field : values) {
            Integer id = field.getId().getFieldId();
            if (id != null && id != 0 && !used.add(id)) throw new IllegalArgumentException("Duplicate field id");
        }
        int next = 0;
        for (var field : values) {
            Integer id = field.getId().getFieldId();
            if (id == null || id == 0) {
                do { next = increment(next); } while (used.contains(next));
                field.getId().setFieldId(next);
                used.add(next);
            }
        }
    }

    public void assignMissing(BIIndEntity indicator, BIAnalysisFieldEntity field) {
        Integer id = field.getId().getFieldId();
        if (id != null && id != 0) return;
        // Every automatic allocator locks the same parent before reading the maximum.
        entities.lock(indicator, LockModeType.PESSIMISTIC_WRITE);
        Integer maximum = fields.maximumFieldId(indicator.getId());
        field.getId().setFieldId(increment(maximum == null ? 0 : Math.max(0, maximum)));
    }

    private static int increment(int value) {
        if (value == Integer.MAX_VALUE) throw new IllegalArgumentException("Field identifier range exhausted");
        return value + 1;
    }
}
