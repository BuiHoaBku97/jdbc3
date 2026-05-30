package org.example.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DBUtils {
    private static final String DB_URL = "jdbc:postgresql://localhost:5432/shop_db";
    private static final String DB_USER = "postgres";
    private static final String DB_PW = "secretkey";

    public static Connection getConnection(){
        try {
            return DriverManager.getConnection(DB_URL, DB_USER, DB_PW);
        }
        catch (SQLException e){
            throw new RuntimeException("Unable to connect to database shop_db", e);
        }
    }
}
