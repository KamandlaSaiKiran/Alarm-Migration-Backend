package com.migration.respository;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

@Repository
public class JdbcRepository {

public List<Map<String,Object>> executeQuery(
Connection conn,String sql)throws SQLException{

List<Map<String,Object>> result=new ArrayList<>();

Statement stmt=conn.createStatement();

ResultSet rs=stmt.executeQuery(sql);

ResultSetMetaData meta=rs.getMetaData();

while(rs.next()){

Map<String,Object> row=new HashMap<>();

for(int i=1;i<=meta.getColumnCount();i++){

row.put(meta.getColumnName(i),
rs.getObject(i));

}

result.add(row);

}

return result;

}

}
