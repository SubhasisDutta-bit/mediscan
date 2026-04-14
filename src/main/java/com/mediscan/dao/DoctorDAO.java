package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import com.mediscan.db.DBConnection;
import com.mediscan.model.Doctor;

public class DoctorDAO {

    public List<Doctor> listAll() {
        String sql = "SELECT id, name, specialization, clinic_hospital, phone, license_number, is_active, created_at, updated_at " +
                     "FROM doctor ORDER BY name";
        
        List<Doctor> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("DoctorDAO.listAll failed", e);
        }
        return out;
    }

    public List<Doctor> searchByName(String query) {
        if (query == null || query.trim().isEmpty()) {
            return listAll();
        }
        
        String sql = "SELECT id, name, specialization, clinic_hospital, phone, license_number, is_active, created_at, updated_at " +
                     "FROM doctor WHERE LOWER(name) LIKE ? ORDER BY name";
        
        List<Doctor> out = new ArrayList<>();
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, "%" + query.trim().toLowerCase() + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    out.add(map(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("DoctorDAO.searchByName failed", e);
        }
        return out;
    }

    public Doctor findById(long id) {
        String sql = "SELECT id, name, specialization, clinic_hospital, phone, license_number, is_active, created_at, updated_at " +
                     "FROM doctor WHERE id = ?";
        
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("DoctorDAO.findById failed", e);
        }
        return null;
    }

    public Doctor findByName(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        
        String sql = "SELECT id, name, specialization, clinic_hospital, phone, license_number, is_active, created_at, updated_at " +
                     "FROM doctor WHERE name = ? LIMIT 1";
                     
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, name.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("DoctorDAO.findByName failed", e);
        }
        return null;
    }

    public long insert(Doctor doc) {
        String sql = "INSERT INTO doctor (name, specialization, clinic_hospital, phone, license_number, is_active) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            
            ps.setString(1, doc.getName());
            ps.setString(2, doc.getSpecialization());
            ps.setString(3, doc.getClinicHospital());
            ps.setString(4, doc.getPhone());
            ps.setString(5, doc.getLicenseNumber());
            ps.setBoolean(6, doc.isActive());
            
            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        long id = rs.getLong(1);
                        doc.setId(id);
                        return id;
                    }
                }
            }
            throw new SQLException("Doctor insert failed, no ID returned");
        } catch (SQLException e) {
            throw new RuntimeException("DoctorDAO.insert failed", e);
        }
    }

    public int update(Doctor doc) {
        String sql = "UPDATE doctor SET name = ?, specialization = ?, " +
                     "clinic_hospital = ?, phone = ?, license_number = ?, is_active = ?, updated_at = NOW() " +
                     "WHERE id = ?";
        
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            
            ps.setString(1, doc.getName());
            ps.setString(2, doc.getSpecialization());
            ps.setString(3, doc.getClinicHospital());
            ps.setString(4, doc.getPhone());
            ps.setString(5, doc.getLicenseNumber());
            ps.setBoolean(6, doc.isActive());
            ps.setLong(7, doc.getId());
            
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("DoctorDAO.update failed", e);
        }
    }

    public long insertOrGetExisting(String name) {
        if (name == null || name.trim().isEmpty()) return -1L;
        
        Doctor existing = findByName(name);
        if (existing != null) {
            return existing.getId();
        }
        
        Doctor newDoc = new Doctor();
        newDoc.setName(name.trim());
        return insert(newDoc);
    }

    private Doctor map(ResultSet rs) throws SQLException {
        Doctor doc = new Doctor();
        doc.setId(rs.getLong("id"));
        doc.setName(rs.getString("name"));
        doc.setSpecialization(rs.getString("specialization"));
        doc.setClinicHospital(rs.getString("clinic_hospital"));
        doc.setPhone(rs.getString("phone"));
        doc.setLicenseNumber(rs.getString("license_number"));
        doc.setActive(rs.getBoolean("is_active"));
        
        Timestamp cAt = rs.getTimestamp("created_at");
        if (cAt != null) doc.setCreatedAt(cAt.toInstant());
        
        Timestamp uAt = rs.getTimestamp("updated_at");
        if (uAt != null) doc.setUpdatedAt(uAt.toInstant());
        
        return doc;
    }
}
