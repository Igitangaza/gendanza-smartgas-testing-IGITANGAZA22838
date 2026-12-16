package rw.gendanza.smartgas.repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import rw.gendanza.smartgas.model.Cylinder;
import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.CylinderStatus;

/** Cylinders saved in the SQL Server table "cylinders". */
public class DbCylinderRepository implements CylinderRepository {
    private final Database db;

    public DbCylinderRepository(Database db) {
        this.db = db;
    }

    /** Updates the cylinder if the serial exists, otherwise inserts a new row. */
    @Override
    public void save(Cylinder c) {
        try (PreparedStatement up = db.connection().prepareStatement(
                "UPDATE cylinders SET size_kg = ?, last_inspection = ?, status = ? WHERE serial = ?")) {
            up.setInt(1, c.getSize().kg());
            up.setDate(2, Date.valueOf(c.getLastInspection()));
            up.setString(3, c.getStatus().name());
            up.setString(4, c.getSerial());
            if (up.executeUpdate() > 0) {
                return;
            }
            try (PreparedStatement ins = db.connection().prepareStatement(
                    "INSERT INTO cylinders (serial, size_kg, last_inspection, status) VALUES (?, ?, ?, ?)")) {
                ins.setString(1, c.getSerial());
                ins.setInt(2, c.getSize().kg());
                ins.setDate(3, Date.valueOf(c.getLastInspection()));
                ins.setString(4, c.getStatus().name());
                ins.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot save cylinder " + c.getSerial() + ": " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<Cylinder> findBySerial(String serial) {
        return list("SELECT * FROM cylinders WHERE serial = ?", serial).stream().findFirst();
    }

    @Override
    public List<Cylinder> findBySize(CylinderSize size) {
        return list("SELECT * FROM cylinders WHERE size_kg = ? ORDER BY serial", size.kg());
    }

    @Override
    public List<Cylinder> findAll() {
        return list("SELECT * FROM cylinders ORDER BY serial", null);
    }

    @Override
    public int count() {
        return Sql.count(db, "cylinders");
    }

    private List<Cylinder> list(String sql, Object value) {
        try (PreparedStatement ps = db.connection().prepareStatement(sql)) {
            if (value instanceof Integer i) {
                ps.setInt(1, i);
            } else if (value != null) {
                ps.setString(1, value.toString());
            }
            List<Cylinder> result = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Cylinder c = new Cylinder(rs.getString("serial"), CylinderSize.fromKg(rs.getInt("size_kg")),
                            rs.getDate("last_inspection").toLocalDate());
                    c.setStatus(CylinderStatus.valueOf(rs.getString("status")));
                    result.add(c);
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read cylinders: " + e.getMessage(), e);
        }
    }
}
