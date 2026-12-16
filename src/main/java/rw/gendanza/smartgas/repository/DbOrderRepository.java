package rw.gendanza.smartgas.repository;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.Payment;
import rw.gendanza.smartgas.model.PaymentMethod;

/**
 * Orders saved in 3 SQL Server tables: "orders", "order_cylinders" (which cylinders each order reserved)
 * and "payments". One save() writes them in a single transaction, so an order is never half-saved.
 */
public class DbOrderRepository implements OrderRepository {
    private final Database db;

    public DbOrderRepository(Database db) {
        this.db = db;
    }

    @Override
    public void save(Order o) {
        Connection con = db.connection();
        try {
            con.setAutoCommit(false);
            boolean isNew;
            try (PreparedStatement up = con.prepareStatement("UPDATE orders SET status = ? WHERE id = ?")) {
                up.setString(1, o.getStatus().name());
                up.setString(2, o.getId());
                isNew = up.executeUpdate() == 0;
            }
            if (isNew) {
                insertOrder(con, o);
            }
            if (o.isPaid() && !hasPayment(con, o.getId())) {
                insertPayment(con, o.getPayment());
            }
            con.commit();
        } catch (SQLException e) {
            try {
                con.rollback();
            } catch (SQLException ignored) {
                // the original error below is the one that matters
            }
            throw new IllegalStateException("Cannot save order " + o.getId() + ": " + e.getMessage(), e);
        } finally {
            try {
                con.setAutoCommit(true);
            } catch (SQLException ignored) {
                // connection already unusable; the next call will report it
            }
        }
    }

    private void insertOrder(Connection con, Order o) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("""
                INSERT INTO orders (id, customer_id, size_kg, quantity, total_rwf, order_date, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
            ps.setString(1, o.getId());
            ps.setString(2, o.getCustomerId());
            ps.setInt(3, o.getSize().kg());
            ps.setInt(4, o.getQuantity());
            ps.setLong(5, o.getTotalRwf());
            ps.setDate(6, Date.valueOf(o.getOrderDate()));
            ps.setString(7, o.getStatus().name());
            ps.executeUpdate();
        }
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO order_cylinders (order_id, serial, seq_no) VALUES (?, ?, ?)")) {
            List<String> serials = o.getCylinderSerials();
            for (int i = 0; i < serials.size(); i++) {
                ps.setString(1, o.getId());
                ps.setString(2, serials.get(i));
                ps.setInt(3, i);
                ps.executeUpdate();
            }
        }
    }

    private boolean hasPayment(Connection con, String orderId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM payments WHERE order_id = ?")) {
            ps.setString(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private void insertPayment(Connection con, Payment p) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO payments (order_id, method, amount_rwf, phone) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, p.orderId());
            ps.setString(2, p.method().name());
            ps.setLong(3, p.amountRwf());
            ps.setString(4, p.phone());
            ps.executeUpdate();
        }
    }

    @Override
    public Optional<Order> findById(String id) {
        return list("SELECT * FROM orders WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public List<Order> findByCustomer(String customerId) {
        return list("SELECT * FROM orders WHERE customer_id = ? ORDER BY id", customerId);
    }

    @Override
    public List<Order> findAll() {
        return list("SELECT * FROM orders ORDER BY id", null);
    }

    @Override
    public int count() {
        return Sql.count(db, "orders");
    }

    private List<Order> list(String sql, String value) {
        try (PreparedStatement ps = db.connection().prepareStatement(sql)) {
            if (value != null) {
                ps.setString(1, value);
            }
            // read all order rows first, then their cylinders and payments (one open result set at a time)
            List<Order> result = new ArrayList<>();
            List<String> statuses = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new Order(rs.getString("id"), rs.getString("customer_id"),
                            CylinderSize.fromKg(rs.getInt("size_kg")), rs.getInt("quantity"), rs.getLong("total_rwf"),
                            rs.getDate("order_date").toLocalDate(), List.of()));
                    statuses.add(rs.getString("status"));
                }
            }
            List<Order> full = new ArrayList<>();
            for (int i = 0; i < result.size(); i++) {
                Order head = result.get(i);
                Order o = new Order(head.getId(), head.getCustomerId(), head.getSize(), head.getQuantity(),
                        head.getTotalRwf(), head.getOrderDate(), serialsOf(head.getId()));
                o.restoreStatus(OrderStatus.valueOf(statuses.get(i)));
                paymentOf(head.getId()).ifPresent(o::setPayment);
                full.add(o);
            }
            return full;
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot read orders: " + e.getMessage(), e);
        }
    }

    private List<String> serialsOf(String orderId) throws SQLException {
        try (PreparedStatement ps = db.connection().prepareStatement(
                "SELECT serial FROM order_cylinders WHERE order_id = ? ORDER BY seq_no")) {
            ps.setString(1, orderId);
            List<String> serials = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    serials.add(rs.getString(1));
                }
            }
            return serials;
        }
    }

    private Optional<Payment> paymentOf(String orderId) throws SQLException {
        try (PreparedStatement ps = db.connection().prepareStatement("SELECT * FROM payments WHERE order_id = ?")) {
            ps.setString(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new Payment(orderId, PaymentMethod.valueOf(rs.getString("method")),
                            rs.getLong("amount_rwf"), rs.getString("phone")));
                }
                return Optional.empty();
            }
        }
    }
}
