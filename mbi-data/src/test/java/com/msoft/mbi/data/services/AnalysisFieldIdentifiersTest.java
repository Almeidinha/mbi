package com.msoft.mbi.data.services;

import com.msoft.mbi.model.*;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AnalysisFieldIdentifiersTest {
    private BIAnalysisFieldEntity field(Integer id) {
        var field = new BIAnalysisFieldEntity();
        field.setId(BiAnalysisFieldId.builder().fieldId(id).build());
        return field;
    }
    @Test void preservesExplicitIdsAndAllocatesDistinctIdsAroundThem() {
        var first=field(null); var second=field(0); var explicit=field(1);
        new AnalysisFieldIdentifiers(null,null).assignForNewIndicator(List.of(first,second,explicit));
        assertEquals(1,explicit.getId().getFieldId());
        assertEquals(2,first.getId().getFieldId());
        assertEquals(3,second.getId().getFieldId());
    }
    @Test void rejectsDuplicateExplicitIdsBeforePersistence() {
        assertThrows(IllegalArgumentException.class,()->new AnalysisFieldIdentifiers(null,null).assignForNewIndicator(List.of(field(7),field(7))));
    }
}
