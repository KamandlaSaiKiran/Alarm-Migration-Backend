package com.migration.service;

import com.migration.model.DbConfig;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DriverManager;

@Service
public class ConnectionService {

    public Connection getConnection(DbConfig config) {

        try {

            Class.forName("oracle.jdbc.driver.OracleDriver");

            String jdbcUrl =
                    "jdbc:oracle:thin:@//"
                    + config.getHost()
                    + ":"
                    + config.getPort()
                    + "/"
                    + config.getServiceName();

            return DriverManager.getConnection(
                    jdbcUrl,
                    config.getUsername(),
                    config.getPassword()
            );

        } catch (Exception e) {

            throw new RuntimeException(
                    "Oracle DB Connection Failed: "
                            + e.getMessage());
        }
    }
}