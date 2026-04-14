package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.DrugInteraction;

public class DrugInteractionDAO {

    /**
     * Checks if two drugs have a known interaction.
     * The checking is bi-directional (A-B or B-A).
     */
    public DrugInteraction checkInteraction(String drug1, String drug2) {
        if (drug1 == null || drug2 == null) return null;
        
        String sql = "SELECT id, drug_a, drug_b, severity, description, recommendation " +
                     "FROM drug_interaction " +
                     "WHERE (LOWER(drug_a) = LOWER(?) AND LOWER(drug_b) = LOWER(?)) " +
                     "   OR (LOWER(drug_a) = LOWER(?) AND LOWER(drug_b) = LOWER(?)) " +
                     "LIMIT 1";
                     
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, drug1.trim());
            ps.setString(2, drug2.trim());
            ps.setString(3, drug2.trim());
            ps.setString(4, drug1.trim());
            
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }
        } catch (SQLException e) {
            System.err.println("[WARN] DrugInteractionDAO.checkInteraction failed: " + e.getMessage());
        }
        return null;
    }

    /**
     * Checks a new drug against an existing list of drugs.
     */
    public List<DrugInteraction> checkInteractionsAgainstList(String newDrug, List<String> currentDrugs) {
        List<DrugInteraction> interactions = new ArrayList<>();
        if (newDrug == null || currentDrugs == null || currentDrugs.isEmpty()) {
            return interactions;
        }
        
        for (String currentDrug : currentDrugs) {
            DrugInteraction interaction = checkInteraction(newDrug, currentDrug);
            if (interaction != null) {
                interactions.add(interaction);
            }
        }
        return interactions;
    }

    private DrugInteraction map(ResultSet rs) throws SQLException {
        DrugInteraction di = new DrugInteraction();
        di.setId(rs.getLong("id"));
        di.setDrugA(rs.getString("drug_a"));
        di.setDrugB(rs.getString("drug_b"));
        di.setSeverity(rs.getString("severity"));
        di.setDescription(rs.getString("description"));
        di.setRecommendation(rs.getString("recommendation"));
        return di;
    }
}
