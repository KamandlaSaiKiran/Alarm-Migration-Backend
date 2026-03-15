package com.migration.service;

import com.migration.model.DbConfig;
import com.migration.model.SqlValidationResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.Executors;

@Service
public class SqlValidationService {
    /**
     * Fast validation only (no execution).
     * Uses Oracle EXPLAIN PLAN to validate that SQL parses and is semantically valid.
     */
    public SqlValidationResult validate(DbConfig dbConfig, String sql) {

        if (dbConfig == null) {
            SqlValidationResult r = new SqlValidationResult(false, null, "dbConfig is required");
            r.setUserMessage("Database connection details are missing.");
            return r;
        }
        if (sql == null || sql.trim().isEmpty()) {
            SqlValidationResult r = new SqlValidationResult(false, null, "sql is required");
            r.setUserMessage("Generated SQL is empty. Please generate SQL first.");
            return r;
        }

        Connection conn = null;
        Statement stmt = null;
        String validateSql = null;

        try {
            conn = connectionService.getConnection(dbConfig);
            stmt = conn.createStatement();

            // Many scripts include a trailing semicolon; remove it to avoid ORA-00911.
            String cleaned = sql.trim();
            if (cleaned.endsWith(";")) {
                cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
            }

            validateSql = "EXPLAIN PLAN FOR " + cleaned;
            stmt.execute(validateSql);

            SqlValidationResult ok = new SqlValidationResult(true,
                    "Validation successful. SQL parsed and EXPLAIN PLAN was generated (no data was modified).",
                    null);
            ok.setStatement(validateSql);
            return ok;

        } catch (SQLException e) {
            SqlValidationResult r = new SqlValidationResult(false, null, e.getMessage());
            r.setStatement(validateSql);

            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("ORA-00947")) {
                r.setErrorCode("ORA-00947");
                r.setUserMessage(
                        "Not enough values in INSERT statement. " +
                                "The number of target columns does not match the number of values returned by the SELECT list. " +
                                "Please verify your column mapping."
                );
            } else {
                r.setUserMessage("Validation failed. Please check the error details.");
            }

            return r;

        } catch (Exception e) {
            SqlValidationResult r = new SqlValidationResult(false, null, e.getMessage());
            r.setStatement(validateSql);
            r.setUserMessage("Validation failed. Please check the error details.");
            return r;

        } finally {
            try {
                if (stmt != null) stmt.close();
            } catch (SQLException ignore) {
            }
            try {
                if (conn != null) conn.close();
            } catch (SQLException ignore) {
            }
        }
    }


    @Autowired
    private ConnectionService connectionService;

    /**
     * Executes the given SQL in a JDBC transaction and ALWAYS rolls back.
     * This allows validating INSERT/SELECT scripts without persisting changes.
     */
    public SqlValidationResult mockRun(DbConfig dbConfig, String sql) {

        if (dbConfig == null) {
            return new SqlValidationResult(false, null, "dbConfig is required");
        }
        if (sql == null || sql.trim().isEmpty()) {
            return new SqlValidationResult(false, null, "sql is required");
        }

        Connection conn = null;
        Statement stmt = null;

        String currentStatement = null;

        try {
            conn = connectionService.getConnection(dbConfig);
            conn.setAutoCommit(false);

            // avoid hanging forever (max 3 minutes)
            try {
                conn.setNetworkTimeout(Executors.newSingleThreadExecutor(), 180_000);
            } catch (Exception ignore) {
                // not supported by all drivers
            }

            stmt = conn.createStatement();
            try {
                stmt.setQueryTimeout(180); // seconds (max 3 minutes)
            } catch (Exception ignore) {
                // not supported by all drivers
            }

            // Supports scripts separated by semicolon. Ignore empty statements.
            // NOTE: do NOT split by semicolon because Oracle SQL can contain semicolons in PL/SQL blocks.
            // UI-generated SQL in this project is typically one statement.
            String[] parts = new String[] { sql };

            int executed = 0;
            for (String p : parts) {
                String s = p == null ? "" : p.trim();
                if (s.isEmpty()) continue;
                currentStatement = s;
                stmt.execute(s);
                executed++;
            }

            conn.rollback();
            return new SqlValidationResult(true,
                    "Mock run successful. Executed " + executed + " statement(s). No DB changes were committed (rolled back).",
                    null);

        } catch (SQLException e) {
            // rollback best-effort
            try {
                if (conn != null) conn.rollback();
            } catch (SQLException ignore) {
            }
            SqlValidationResult r = new SqlValidationResult(false, null, e.getMessage());
            r.setStatement(currentStatement);

            // ORA-00947 handling
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("ORA-00947")) {
                r.setErrorCode("ORA-00947");
                r.setUserMessage(
                        "Not enough values in INSERT statement. " +
                                "This usually means the number of columns in INSERT(...) does not match the number of values in VALUES(...) or SELECT list. " +
                                "Please verify your column mapping and ensure every target column has a corresponding value/transformation."
                );
            } else {
                r.setUserMessage("SQL mock run failed. Please check the error details and the failing statement.");
            }

            return r;

        } catch (Exception e) {
            try {
                if (conn != null) conn.rollback();
            } catch (SQLException ignore) {
            }
            SqlValidationResult r = new SqlValidationResult(false, null, e.getMessage());
            r.setStatement(currentStatement);
            r.setUserMessage("SQL mock run failed. Please check the error details and the failing statement.");
            return r;

        } finally {
            try {
                if (stmt != null) stmt.close();
            } catch (SQLException ignore) {
            }
            try {
                if (conn != null) conn.close();
            } catch (SQLException ignore) {
            }
        }
    }
}
