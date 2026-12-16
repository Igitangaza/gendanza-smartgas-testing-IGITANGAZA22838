package rw.gendanza.smartgas.repository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

/**
 * The SmartGas database on Microsoft SQL Server.
 * Connection details come from database.properties in the project folder.
 * Opening it creates the database (GendanzaSmartGas) and its 5 tables the first time;
 * after that the saved data is simply read back.
 */
public class Database implements AutoCloseable {
    public static final String CONFIG_FILE = "database.properties";

    private final String name;
    private final Connection connection;

    /** Opens the database described in database.properties. */
    public static Database open() {
        Properties p = loadConfig();
        return new Database(p.getProperty("db.url"), p.getProperty("db.name"),
                p.getProperty("db.user"), p.getProperty("db.password"));
    }

    /** Settings from database.properties; the password has no default and must be set there. */
    public static Properties loadConfig() {
        Properties p = new Properties();
        p.setProperty("db.url", "jdbc:sqlserver://localhost:1433;encrypt=true;trustServerCertificate=true");
        p.setProperty("db.name", "GendanzaSmartGas");
        p.setProperty("db.user", "sa");
        p.setProperty("db.password", "");    // never in the code: set it in database.properties
        Path file = Path.of(CONFIG_FILE);
        if (Files.exists(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                p.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + CONFIG_FILE + ": " + e.getMessage(), e);
            }
        }
        return p;
    }

    /**
     * @param serverUrl JDBC URL of the SQL Server, without a database name
     * @param name      database to use; it is created if it does not exist yet
     */
    public Database(String serverUrl, String name, String user, String password) {
        if (name == null || !name.matches("[A-Za-z][A-Za-z0-9_]{0,63}")) {
            throw new IllegalArgumentException("Invalid database name: " + name);
        }
        this.name = name;
        try {
            try (Connection server = DriverManager.getConnection(serverUrl, user, password);
                 Statement st = server.createStatement()) {
                st.execute("IF DB_ID(N'" + name + "') IS NULL CREATE DATABASE [" + name + "]");
            }
            connection = DriverManager.getConnection(serverUrl + ";databaseName=" + name, user, password);
            createTables();
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot connect to SQL Server (" + serverUrl + "). "
                    + "Is it running? Start it with: docker start smartgas-sql   [" + e.getMessage() + "]", e);
        }
    }

    private void createTables() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("""
                    IF OBJECT_ID(N'dbo.customers', N'U') IS NULL
                    CREATE TABLE dbo.customers (
                        id          NVARCHAR(20)  NOT NULL PRIMARY KEY,
                        name        NVARCHAR(100) NOT NULL,
                        phone       NVARCHAR(20)  NOT NULL UNIQUE,
                        distance_km FLOAT         NOT NULL
                    )""");
            st.execute("""
                    IF OBJECT_ID(N'dbo.cylinders', N'U') IS NULL
                    CREATE TABLE dbo.cylinders (
                        serial          NVARCHAR(20) NOT NULL PRIMARY KEY,
                        size_kg         INT          NOT NULL,
                        last_inspection DATE         NOT NULL,
                        status          NVARCHAR(20) NOT NULL
                    )""");
            st.execute("""
                    IF OBJECT_ID(N'dbo.orders', N'U') IS NULL
                    CREATE TABLE dbo.orders (
                        id          NVARCHAR(20) NOT NULL PRIMARY KEY,
                        customer_id NVARCHAR(20) NOT NULL REFERENCES dbo.customers(id),
                        size_kg     INT          NOT NULL,
                        quantity    INT          NOT NULL,
                        total_rwf   BIGINT       NOT NULL,
                        order_date  DATE         NOT NULL,
                        status      NVARCHAR(20) NOT NULL
                    )""");
            st.execute("""
                    IF OBJECT_ID(N'dbo.order_cylinders', N'U') IS NULL
                    CREATE TABLE dbo.order_cylinders (
                        order_id NVARCHAR(20) NOT NULL REFERENCES dbo.orders(id),
                        serial   NVARCHAR(20) NOT NULL REFERENCES dbo.cylinders(serial),
                        seq_no INT          NOT NULL,
                        PRIMARY KEY (order_id, serial)
                    )""");
            st.execute("""
                    IF OBJECT_ID(N'dbo.payments', N'U') IS NULL
                    CREATE TABLE dbo.payments (
                        order_id   NVARCHAR(20) NOT NULL PRIMARY KEY REFERENCES dbo.orders(id),
                        method     NVARCHAR(10) NOT NULL,
                        amount_rwf BIGINT       NOT NULL,
                        phone      NVARCHAR(20) NULL
                    )""");
        }
    }

    /** Deletes all rows from the 5 tables (children first). Used by the tests to start clean. */
    public void clearAllTables() {
        try (Statement st = connection.createStatement()) {
            for (String table : new String[] {"payments", "order_cylinders", "orders", "cylinders", "customers"}) {
                st.executeUpdate("DELETE FROM " + table);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot clear tables: " + e.getMessage(), e);
        }
    }

    public Connection connection() {
        return connection;
    }

    public String name() {
        return name;
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot close database: " + e.getMessage(), e);
        }
    }
}
