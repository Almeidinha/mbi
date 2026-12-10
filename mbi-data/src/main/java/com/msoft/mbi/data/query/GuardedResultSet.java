package com.msoft.mbi.data.query;

import com.msoft.mbi.cube.limits.ReportBudget;
import com.msoft.mbi.cube.limits.ReportLimitException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.ResultSet;

/** Bounds values at the JDBC-to-cube boundary, including drivers returning materialized LOBs. */
final class GuardedResultSet {
    private GuardedResultSet() { }
    static ResultSet wrap(ResultSet delegate,ReportBudget budget) {
        return (ResultSet) Proxy.newProxyInstance(ResultSet.class.getClassLoader(),new Class<?>[]{ResultSet.class},
                (proxy,method,args) -> {
                    budget.check();
                    Object value;
                    try { value = method.invoke(delegate,args); }
                    catch (InvocationTargetException exception) { throw exception.getCause(); }
                    if (value instanceof String text) budget.value(text);
                    if (value instanceof byte[] bytes && bytes.length > budget.limits().valueCharacters())
                        throw new ReportLimitException("REPORT_VALUE_LIMIT");
                    if (value instanceof java.sql.Clob || value instanceof java.sql.Blob)
                        throw new IllegalArgumentException("LOB reporting fields require an explicit bounded SQL projection");
                    return value;
                });
    }
}
