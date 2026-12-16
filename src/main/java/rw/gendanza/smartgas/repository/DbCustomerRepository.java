package rw.gendanza.smartgas.repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import rw.gendanza.smartgas.model.Customer;

/** Customers saved in the SQL Server table "customers". */
public class DbCustomerRepository implements CustomerRepository {
    private final Database db;

    public DbCustomerRepository(Database db) {
        this.db = db;
    }

    /** Updates the customer if the id exists, otherwise inserts a new row. */
    @Override
    public void save(Customer c) {
        try (PreparedStatement up = db.connection().prepareStatement(
                "UPDATE customers SET name = ?, phone = ?, distance_km = ? WHERE id = ?")) {
            up.setString(1, c.getName());
            up.setString(2, c.getPhone());
            up.setDouble(3, c.getDistanceKm());
            up.setString(4, c.getId());
            if (up.executeUpdate() > 0) {
                return;
            }
            try (PreparedStatement ins = db.connection().prepareStatement(
                    "INSERT INTO customers (id, name, phone, distance_km) VALUES (?, ?, ?, ?)")) {
                ins.setString(1, c.getId());
                ins.setString(2, c.getName());
                ins.setString(3, c.getPhone());
                ins.setDouble(4, c.getDistanceKm());
                ins.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot save customer " + c.getId() + ": " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Customer> findById(String id) {
        return list("SELECT * FROM customers WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public Optional<Customer> findByPhone(String phone) {
        return list("SELECT * FROM customers WHERE phone = ?", phone).stream().findFirst();
    }

    @Override
    public List<Customer> findAll() {
        return list("SELECT * FROM customers ORDER BY id", null);
    }

    @Override
    public int count() {
        return Sql.count(db, "customers");
    }

    private List<Customer> list(String sql, String value) {
        try (PreparedStatement ps = db.connection().prepareStatement(sql)) {
            if (value != null) {
                ps.setString(1, value);
            }
            List<Customer> result = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new Customer(rs.getString("id"), rs.getString("name"),
                            rs.getString("phone"), rs.getDouble("distance_km")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read customers: " + e.getMessage(), e);
        }
    }
}
