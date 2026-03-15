package com.migration.util;

import org.springframework.stereotype.Component;

import com.migration.model.ColumnMapping;
import com.migration.model.MigrationRequest;

@Component
public class SqlBuilder {

public String buildPreviewQuery(MigrationRequest req){

StringBuilder sql=new StringBuilder();

sql.append("SELECT ");

int added = 0;
for (ColumnMapping m : req.getMappings()) {
    if (m == null) continue;
    String expr = m.getTransformation();
    if (expr == null) continue;
    expr = expr.trim();
    if (expr.isEmpty()) continue;

    if (added > 0) sql.append(",");
    sql.append(expr);
    added++;
}

// Avoid ORA-00936 when mappings contain empty transformations
if (added == 0) {
    sql.append("1 AS PREVIEW");
}

sql.append(" FROM ").append(req.getSourceTable());

appendAlarmTypeFilter(sql, req);

sql.append(" FETCH FIRST 10 ROWS ONLY");

return sql.toString();

}

public String buildWhereClause(MigrationRequest req) {

    if (req == null || req.getAlarmTypes() == null || req.getAlarmTypes().isEmpty()) {
        return "";
    }

    // Assumption: source has a column named ALARM_TYPE. If different, we can make it configurable.
    boolean exclude = req.getAlarmTypeFilterMode() != null
            && req.getAlarmTypeFilterMode().equalsIgnoreCase("EXCLUDE");

    StringBuilder where = new StringBuilder();
    where.append(" WHERE ALARM_TYPE ");
    where.append(exclude ? "NOT IN" : "IN");
    where.append(" (");
    for (int i = 0; i < req.getAlarmTypes().size(); i++) {
        String t = req.getAlarmTypes().get(i);
        if (t == null) continue;
        where.append("'").append(t.replace("'", "''")).append("'");
        if (i < req.getAlarmTypes().size() - 1) {
            where.append(",");
        }
    }
    where.append(")");
    return where.toString();
}

private void appendAlarmTypeFilter(StringBuilder sql, MigrationRequest req) {
    String where = buildWhereClause(req);
    if (!where.isEmpty()) {
        sql.append(where);
    }
}

}
