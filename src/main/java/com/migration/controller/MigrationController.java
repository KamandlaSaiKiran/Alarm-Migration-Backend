package com.migration.controller;

import com.migration.model.ColumnMapping;
import com.migration.model.DbConfig;
import com.migration.model.MigrationRequest;
import com.migration.model.MigrationScript;
import com.migration.model.SqlValidationRequest;
import com.migration.model.SqlValidationResult;
import com.migration.respository.JdbcRepository;
import com.migration.service.ConnectionService;
import com.migration.service.MigrationService;
import com.migration.service.SqlValidationService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/migration")
@CrossOrigin
public class MigrationController {

    @Autowired
    private MigrationService migrationService;

    @Autowired
    private ConnectionService connectionService;
    
    @Autowired
    private JdbcRepository jdbcRepository;

    @Autowired
    private SqlValidationService sqlValidationService;

    /**
     * Parse SQL
     */
    @PostMapping("/parse-sql")
    public MigrationScript parseSql(@RequestBody MigrationRequest request) {

        return migrationService.parseSql(request);

    }


    /**
     * Dry Run Preview
     */
    @PostMapping("/dry-run")
    public List<Map<String, Object>> dryRun(
            @RequestBody MigrationRequest request) {

        return migrationService.dryRun(request);

    }


    /**
     * Generate SQL Script
     */
    @PostMapping("/generate-script")
    public String generateScript(
            @RequestBody MigrationRequest request) {

        return migrationService.generateScript(request);

    }
    
    
    /**
     * Mock-run the generated SQL without modifying DB.
     * Executes the SQL in a transaction and ALWAYS rolls back.
     */
    @PostMapping("/mock-run")
    public SqlValidationResult mockRun(@RequestBody SqlValidationRequest request) {

        return sqlValidationService.mockRun(
                request.getDbConfig(),
                request.getSql()
        );

    }

    /**
     * Test Oracle Connection
     */
    @PostMapping("/test-connection")
    public String testConnection(@RequestBody DbConfig config) {

        try {

            Connection conn = connectionService.getConnection(config);

            conn.close();

            return "Oracle Connection Successful";

        } catch (Exception e) {

            return "Connection Failed : " + e.getMessage();

        }

    }
    
    /**
     * Fast SQL validation (no execution).
     * Uses EXPLAIN PLAN to validate parsing/semantics.
     */
    @PostMapping("/validate-sql")
    public SqlValidationResult validateSql(@RequestBody SqlValidationRequest request) {

        return sqlValidationService.validate(
                request.getDbConfig(),
                request.getSql()
        );

    }
    
    /**
     * Fetch distinct alarm types for UI dropdown
     */
    @PostMapping("/alarm-types")
    public List<String> alarmTypes(@RequestBody DbConfig config) {

        try {
            Connection conn = connectionService.getConnection(config);

            List<Map<String, Object>> rows = jdbcRepository.executeQuery(
                    conn,
                    "SELECT DISTINCT alarm_type AS ALARM_TYPE FROM alarm_rules_1 ORDER BY alarm_type"
            );

            conn.close();

            return rows.stream()
                    .map(r -> r.get("ALARM_TYPE"))
                    .filter(v -> v != null)
                    .map(Object::toString)
                    .toList();

        } catch (Exception e) {
            throw new RuntimeException("Failed to load alarm types: " + e.getMessage());
        }
    }

}