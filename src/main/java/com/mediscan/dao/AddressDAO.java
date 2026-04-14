
package com.mediscan.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import com.mediscan.db.DBConnection;
import com.mediscan.model.Address;

public class AddressDAO {

    public Address getById(long id) throws Exception {
        String sql = "SELECT address_id, street1, street2, city, state, country, pincode FROM address WHERE address_id=?";
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Address a = new Address();
                a.setAddressId(rs.getLong("address_id"));
                a.setStreet1(rs.getString("street1"));
                a.setStreet2(rs.getString("street2"));
                a.setCity(rs.getString("city"));
                a.setState(rs.getString("state"));
                a.setCountry(rs.getString("country"));
                a.setPincode(rs.getString("pincode"));
                return a;
            }
        }
    }

    public long insert(Address a) throws Exception {
        String sql = "INSERT INTO address (street1, street2, city, state, country, pincode, created_at, updated_at) VALUES (?,?,?,?,?,?, NOW(), NOW())";
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, a.getStreet1());
            ps.setString(2, a.getStreet2());
            ps.setString(3, a.getCity());
            ps.setString(4, a.getState());
            ps.setString(5, a.getCountry());
            ps.setString(6, a.getPincode());
            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) return rs.getLong(1);
                }
            }
        }
        return -1L;
    }

    public void update(Address a) throws Exception {
        String sql = "UPDATE address SET street1=?, street2=?, city=?, state=?, country=?, pincode=?, updated_at=NOW() WHERE address_id=?";
        try (Connection c = DBConnection.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, a.getStreet1());
            ps.setString(2, a.getStreet2());
            ps.setString(3, a.getCity());
            ps.setString(4, a.getState());
            ps.setString(5, a.getCountry());
            ps.setString(6, a.getPincode());
            ps.setLong(7, a.getAddressId());
            ps.executeUpdate();
        }
    }
}
