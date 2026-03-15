package com.migration.model;

import java.util.List;

public class MigrationRequest {

private DbConfig dbConfig;

private String referenceSql;

private String sourceTable;

private String targetTable;

private List<ColumnMapping> mappings;

private List<String> alarmTypes;

// INCLUDE (default): ALARM_TYPE IN (...)
// EXCLUDE: ALARM_TYPE NOT IN (...)
private String alarmTypeFilterMode;

public DbConfig getDbConfig(){return dbConfig;}
public void setDbConfig(DbConfig dbConfig){this.dbConfig=dbConfig;}

public String getReferenceSql(){return referenceSql;}
public void setReferenceSql(String referenceSql){
this.referenceSql=referenceSql;}

public String getSourceTable(){return sourceTable;}
public void setSourceTable(String sourceTable){
this.sourceTable=sourceTable;}

public String getTargetTable(){return targetTable;}
public void setTargetTable(String targetTable){
this.targetTable=targetTable;}

public List<ColumnMapping> getMappings(){return mappings;}
public void setMappings(List<ColumnMapping> mappings){
this.mappings=mappings;}

public List<String> getAlarmTypes(){return alarmTypes;}
public void setAlarmTypes(List<String> alarmTypes){
this.alarmTypes=alarmTypes;}

public String getAlarmTypeFilterMode(){return alarmTypeFilterMode;}
public void setAlarmTypeFilterMode(String alarmTypeFilterMode){
this.alarmTypeFilterMode=alarmTypeFilterMode;}

}
