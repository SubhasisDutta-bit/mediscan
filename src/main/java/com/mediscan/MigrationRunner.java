package com.mediscan;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.Statement;

import com.mediscan.db.DBConnection;

/**
 * Simple utility to run SQL migration scripts
 */
public class MigrationRunner {
    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Usage: java MigrationRunner <sql-file-path>");
            System.out.println("Example: java MigrationRunner sql/AddMedicationPrice.sql");
            return;
        }
        
        String sqlFile = args[0];
        
        try {
            // Read SQL file
            String sql = new String(Files.readAllBytes(Paths.get(sqlFile)));
            
            // Execute on database
            try (Connection conn = DBConnection.getInstance().getConnection();
                 Statement stmt = conn.createStatement()) {
                stmt.execute(sql);
                System.out.println("✓ Migration executed successfully: " + sqlFile);
            }
            
        } catch (IOException e) {
            System.err.println("Error reading SQL file: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Error executing migration: " + e.getMessage());
            e.printStackTrace();
        }
    }
}


