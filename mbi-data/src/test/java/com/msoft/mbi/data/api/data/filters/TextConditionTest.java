package com.msoft.mbi.data.api.data.filters;
import com.msoft.mbi.data.api.data.indicator.Field;
import com.msoft.mbi.data.api.data.util.BIUtil;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TextConditionTest {
    @Test void dollarSignsAndBackslashesAreLiteralFilterData() throws Exception {
        Field field = new Field(); field.setName("name"); field.setTableNickname(""); field.setDataType("S");
        TextCondition condition = new TextCondition(field,"=","cost$1\\folder");
        // toString populates the placeholder values used by applyValues.
        condition.toString();
        String sql = condition.applyValues("SELECT * FROM sales WHERE name = ?",0);
        assertTrue(sql.contains("cost$1\\\\folder"));
    }
    @Test void invalidNumericValuesCannotBecomeSql() {
        assertThrows(IllegalArgumentException.class, () -> BIUtil.formatDoubleToTextObject("0 OR 1=1",2));
    }
}
