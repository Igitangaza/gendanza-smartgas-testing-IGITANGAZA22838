package rw.gendanza.smartgas.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Small helper shared by the database repositories. */
final class Sql {
    private Sql() {
    }

    static int count(Database db, String table) {
        try (Statement st = db.connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot count " + table + ": " + e.getMessage(), e);
        }
    }
}
