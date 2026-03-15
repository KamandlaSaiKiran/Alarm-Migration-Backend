package com.migration.service;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.migration.model.MigrationRequest;
import com.migration.respository.JdbcRepository;
import com.migration.util.SqlBuilder;

@Service
public class DryRunService {

@Autowired
ConnectionService connService;

@Autowired
JdbcRepository repo;

@Autowired
SqlBuilder builder;

public List<Map<String,Object>> preview(
MigrationRequest req){

try{

Connection conn=
connService.getConnection(req.getDbConfig());

String sql=builder.buildPreviewQuery(req);

return repo.executeQuery(conn,sql);

}catch(Exception e){

throw new RuntimeException(e.getMessage());

}

}

}
