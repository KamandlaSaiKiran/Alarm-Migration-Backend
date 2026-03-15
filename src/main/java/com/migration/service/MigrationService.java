package com.migration.service;

import com.migration.model.ColumnMapping;
import com.migration.model.DbConfig;
import com.migration.model.MigrationRequest;
import com.migration.model.MigrationScript;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class MigrationService {

    @Autowired
    private SqlParserService sqlParserService;

    @Autowired
    private DryRunService dryRunService;

    @Autowired
    private SqlGeneratorService sqlGeneratorService;


    /**
     * Parse reference SQL and extract column mappings
     */
    public MigrationScript parseSql(MigrationRequest request) {

        return sqlParserService.parse(
                request.getReferenceSql(),
                request.getDbConfig()
        );
    }


    /**
     * Execute preview query (Dry Run)
     */
    public List<Map<String, Object>> dryRun(MigrationRequest request) {

        if (request.getDbConfig() == null) {
            throw new RuntimeException("dbConfig is required for dry-run");
        }

        // Ensure source/target table are derived from reference SQL when not provided.
        // Dry run builder relies on req.getSourceTable().
        if (request.getSourceTable() == null && request.getReferenceSql() != null) {
            MigrationScript parsed = sqlParserService.parse(
                    request.getReferenceSql(),
                    request.getDbConfig()
            );
            request.setSourceTable(parsed.getSourceTable());
            // targetTable not required for dry-run, but set for completeness
            if (request.getTargetTable() == null) {
                request.setTargetTable(parsed.getTargetTable());
            }
        }

        return dryRunService.preview(request);

    }


    /**
     * Generate final migration SQL
     */
    public String generateScript(MigrationRequest request) {

        // If UI doesn't send source/target table explicitly, derive from reference SQL
        // so generated script never contains null table names.
        if ((request.getSourceTable() == null || request.getTargetTable() == null)
                && request.getReferenceSql() != null) {

            MigrationScript parsed = sqlParserService.parse(
                    request.getReferenceSql(),
                    request.getDbConfig()
            );

            if (request.getSourceTable() == null) {
                request.setSourceTable(parsed.getSourceTable());
            }
            if (request.getTargetTable() == null) {
                request.setTargetTable(parsed.getTargetTable());
            }
        }

        return sqlGeneratorService.generate(request);

    }

}