package com.migration.service;

import com.migration.model.ColumnMapping;
import com.migration.model.DbConfig;
import com.migration.model.MigrationScript;

import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;

import net.sf.jsqlparser.statement.insert.Insert;
import net.sf.jsqlparser.statement.select.*;

import net.sf.jsqlparser.schema.Column;

import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.Function;
import net.sf.jsqlparser.expression.CaseExpression;
import net.sf.jsqlparser.expression.CastExpression;
import net.sf.jsqlparser.expression.operators.relational.ExpressionList;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SqlParserService {

    private String norm(String s) {
        if (s == null) return "";
        // normalize whitespace + case so logically identical rows de-dupe
        return s.trim().replaceAll("\\s+", " ").toUpperCase();
    }
    private String extractFirstColumnName(Expression expr) {
        if (expr == null) return null;

        if (expr instanceof Column) {
            return ((Column) expr).getColumnName();
        }

        if (expr instanceof Function) {
            Function f = (Function) expr;
            if (f.getParameters() != null && f.getParameters().getExpressions() != null && !f.getParameters().getExpressions().isEmpty()) {
                return extractFirstColumnName(f.getParameters().getExpressions().get(0));
            }
        }

        if (expr instanceof CastExpression) {
            return extractFirstColumnName(((CastExpression) expr).getLeftExpression());
        }

        // Fallback: try to strip qualifiers from toString
        String s = expr.toString();
        if (s == null) return null;
        int dot = s.lastIndexOf('.');
        if (dot >= 0 && dot < s.length() - 1) s = s.substring(dot + 1);
        return s;
    }
	
	@Autowired
	private ConnectionService ConnectionService;
	
	
	

    public MigrationScript parse(String sql, DbConfig dbConfig) {

        // ConnectionService returns a java.sql.Connection; wrap it into a DataSource for JdbcTemplate.
        var conn = ConnectionService.getConnection(dbConfig);
        JdbcTemplate jdbcTemplate = new JdbcTemplate(new SingleConnectionDataSource(conn, true));
    	
        MigrationScript script = new MigrationScript();

        List<ColumnMapping> mappings = new ArrayList<>();
        List<String> joins = new ArrayList<>();
        List<String> groupByColumns = new ArrayList<>();
        
        try {

            Statement stmt = CCJSqlParserUtil.parse(sql);

            if (!(stmt instanceof Insert)) {
                throw new RuntimeException("Only INSERT INTO SELECT supported");
            }

            Insert insertStmt = (Insert) stmt;

            // TARGET TABLE
            script.setTargetTable(insertStmt.getTable().getName());

            Select select = insertStmt.getSelect();

            if (!(select.getSelectBody() instanceof PlainSelect)) {
                throw new RuntimeException("Only PlainSelect supported");
            }

            PlainSelect body = (PlainSelect) select.getSelectBody();

            // SOURCE TABLE
            script.setSourceTable(body.getFromItem().toString());

            // JOINS
            if (body.getJoins() != null) {
                for (Join join : body.getJoins()) {
                    joins.add(join.toString());
                }
            }

            script.setJoins(joins);

            // GROUP BY
            if (body.getGroupBy() != null &&
                body.getGroupBy().getGroupByExpressionList() != null) {

                for (Expression exp :
                        body.getGroupBy()
                                .getGroupByExpressionList()
                                .getExpressions()) {

                    groupByColumns.add(exp.toString());
                }
            }

            script.setGroupByColumns(groupByColumns);

            // SELECT ITEMS
            List<SelectItem> selectItems = body.getSelectItems();

            // TARGET COLUMNS
            List<Column> targetColumns = insertStmt.getColumns();

            Set<String> seenRows = new HashSet<>();

            for (int i = 0; i < selectItems.size(); i++) {

                SelectItem item = selectItems.get(i);

                ColumnMapping mapping = new ColumnMapping();

                Expression expr = null;

                if (item instanceof SelectExpressionItem) {
                    expr = ((SelectExpressionItem) item).getExpression();
                }

                if (expr == null) continue;

                // TARGET COLUMN
                if (targetColumns != null && i < targetColumns.size()) {
                    mapping.setTargetColumn(
                            targetColumns.get(i).getColumnName()
                    );
                }

                // TRANSFORMATION
                mapping.setTransformation(expr.toString());

                // SIMPLE COLUMN
                if (expr instanceof Column) {

                    Column col = (Column) expr;
                    mapping.setSourceColumn(col.getColumnName());
                }

                // FUNCTION (SUM, COUNT, NVL, SUBSTR etc.)
                else if (expr instanceof Function) {

                    Function func = (Function) expr;

                    String funcName = func.getName();

                    if (funcName != null &&
                            (funcName.equalsIgnoreCase("SUM")
                                    || funcName.equalsIgnoreCase("COUNT")
                                    || funcName.equalsIgnoreCase("MAX")
                                    || funcName.equalsIgnoreCase("MIN")
                                    || funcName.equalsIgnoreCase("AVG"))) {

                        mapping.setAggregate(true);
                    }

                    if (func.getParameters() != null &&
                            func.getParameters().getExpressions() != null &&
                            !func.getParameters().getExpressions().isEmpty()) {

                        // For nested functions like NVL(SUBSTR(DESCRIPTION,...), 'x')
                        // derive the first underlying column name recursively.
                        Expression firstArg = func.getParameters().getExpressions().get(0);
                        String source = extractFirstColumnName(firstArg);
                        mapping.setSourceColumn(source != null ? source : firstArg.toString());
                    }
                }

                // CAST
                else if (expr instanceof CastExpression) {

                    CastExpression cast = (CastExpression) expr;

                    mapping.setSourceColumn(
                            cast.getLeftExpression().toString()
                    );
                }

                // CASE
                else if (expr instanceof CaseExpression) {

                    CaseExpression caseExpr = (CaseExpression) expr;

                    if (caseExpr.getElseExpression() != null) {
                        mapping.setSourceColumn(caseExpr.getElseExpression().toString());
                    } else {
                        mapping.setSourceColumn(expr.toString());
                    }
                }

                String sig =
                        norm(mapping.getSourceColumn()) + "||" +
                        norm(mapping.getTargetColumn()) + "||" +
                        norm(mapping.getTransformation());

                if (seenRows.add(sig)) {
                    mappings.add(mapping);
                }
            }

         // ADD MISSING TARGET TABLE COLUMNS

            List<String> targetTableColumns = getTargetTableColumns(script.getTargetTable(),jdbcTemplate);

            for (String column : targetTableColumns) {

                boolean exists = mappings.stream()
                        .anyMatch(m -> column.equalsIgnoreCase(m.getTargetColumn()));

                if (!exists) {

                    ColumnMapping mapping = new ColumnMapping();

                    mapping.setTargetColumn(column);
                    mapping.setSourceColumn("");
                    mapping.setTransformation("");

                    String sig =
                            norm(mapping.getSourceColumn()) + "||" +
                            norm(mapping.getTargetColumn()) + "||" +
                            norm(mapping.getTransformation());

                    if (seenRows.add(sig)) {
                        mappings.add(mapping);
                    }
                }
            }

            script.setMappings(mappings);

        }

        catch (Exception e) {

            throw new RuntimeException(
                    "SQL Parsing Failed: " + e.getMessage()
            );
        }

        return script;
    }
    
    private List<String> getTargetTableColumns(String tableName,JdbcTemplate jdbcTemplate) {

        // Text blocks require Java 15+. To keep compatibility, use a regular string.
        String sql =
                "SELECT COLUMN_NAME " +
                "FROM ALL_TAB_COLUMNS " +
                "WHERE TABLE_NAME = ? " +
                "ORDER BY COLUMN_ID";

        return jdbcTemplate.queryForList(
                sql,
                String.class,
                tableName.toUpperCase()
        );
    }
}