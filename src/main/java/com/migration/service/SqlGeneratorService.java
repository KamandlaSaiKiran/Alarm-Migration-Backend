package com.migration.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.migration.model.ColumnMapping;
import com.migration.model.MigrationRequest;
import com.migration.util.SqlBuilder;

@Service
public class SqlGeneratorService {

@Autowired
SqlBuilder sqlBuilder;

public String generate(MigrationRequest req){

StringBuilder sql=new StringBuilder();

sql.append("INSERT INTO ")
.append(req.getTargetTable())
.append("(");

for(ColumnMapping m:req.getMappings()){

if(m==null) continue;
if(m.getTargetColumn()==null || m.getTargetColumn().trim().isEmpty()) continue;
sql.append(m.getTargetColumn()).append(",");

}

if (sql.charAt(sql.length()-1)==',') {
  sql.deleteCharAt(sql.length()-1);
}

sql.append(")\nSELECT ");

for(ColumnMapping m:req.getMappings()){

if(m==null) continue;
if(m.getTransformation()==null || m.getTransformation().trim().isEmpty()) continue;
sql.append(m.getTransformation()).append(",");

}

if (sql.charAt(sql.length()-1)==',') {
  sql.deleteCharAt(sql.length()-1);
}

sql.append("\nFROM ")
.append(req.getSourceTable());

sql.append(sqlBuilder.buildWhereClause(req));

return sql.toString();

}

}
