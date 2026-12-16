package rw.gendanza.smartgas.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.time.LocalDate;
import java.util.Properties;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.CylinderStatus;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.PaymentMethod;
import rw.gendanza.smartgas.payment.FakeMoMoGateway;
import rw.gendanza.smartgas.repository.Database;
import rw.gendanza.smartgas.repository.DbCustomerRepository;
import rw.gendanza.smartgas.repository.DbCylinderRepository;
import rw.gendanza.smartgas.repository.DbOrderRepository;
import rw.gendanza.smartgas.service.BillingService;
import rw.gendanza.smartgas.service.ComplianceService;
import rw.gendanza.smartgas.service.CustomerService;
import rw.gendanza.smartgas.service.InventoryService;
import rw.gendanza.smartgas.service.OrderService;

/**
 * IT-DB (database): the real services save to Microsoft SQL Server. After the connection is closed and opened
 * again (like closing and restarting the app), every customer, order, payment and cylinder is still there.
 * Uses a separate test database (GendanzaSmartGas_Test), so the real data is never touched.
 * If SQL Server is not running, this test is skipped with a message instead of failing.
 */
class DatabaseIntegrationTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 17);

    private Properties config;
    private String testDb;

    /** All the real services wired to the SQL Server database, exactly like Main. */
    private record App(Database db, DbCustomerRepository customerRepo, DbOrderRepository orderRepo,
                       DbCylinderRepository cylinderRepo, CustomerService customers, InventoryService inventory,
                       OrderService orders) {
        static App open(Properties config, String dbName) {
            Database db = new Database(config.getProperty("db.url"), dbName,
                    config.getProperty("db.user"), config.getProperty("db.password"));
            var customerRepo = new DbCustomerRepository(db);
            var orderRepo = new DbOrderRepository(db);
            var cylinderRepo = new DbCylinderRepository(db);
            var compliance = new ComplianceService(cylinderRepo);
            var inventory = new InventoryService(cylinderRepo, compliance);
            var billing = new BillingService(new FakeMoMoGateway());
            return new App(db, customerRepo, orderRepo, cylinderRepo, new CustomerService(customerRepo, orderRepo),
                    inventory, new OrderService(orderRepo, customerRepo, inventory, billing));
        }
    }

    @BeforeEach
    void startClean() {
        config = Database.loadConfig();
        testDb = config.getProperty("db.name") + "_Test";
        App app;
        try {
            app = App.open(config, testDb);
        } catch (IllegalStateException e) {
            assumeTrue(false, "IT-DB skipped: SQL Server is not running (" + e.getMessage() + ")");
            return;
        }
        app.db().clearAllTables();
        app.db().close();
    }

    @Test
    @DisplayName("IT-DB: data saved in SQL Server is still there after the connection is closed and reopened")
    void dataSurvivesRestart() {
        // --- first run: register, restock, order, pay
        App first = App.open(config, testDb);
        first.customers().register("Eddy Samuel", "0788123456", 4.0);
        first.inventory().restock(CylinderSize.KG12, 5, TODAY.minusMonths(1));
        Order placed = first.orders().placeOrder("C001", 12, 2, TODAY);
        first.orders().pay(placed.getId(), PaymentMethod.MOMO, "0788123456");
        long total = placed.getTotalRwf();
        first.db().close();

        // --- second run: connect again
        App second = App.open(config, testDb);
        assertEquals(1, second.customerRepo().count());
        assertEquals("Eddy Samuel", second.customerRepo().findById("C001").orElseThrow().getName());

        Order saved = second.orderRepo().findById("ORD-0001").orElseThrow();
        assertEquals(OrderStatus.CONFIRMED, saved.getStatus());
        assertEquals(total, saved.getTotalRwf());
        assertEquals(TODAY, saved.getOrderDate());
        assertEquals(2, saved.getCylinderSerials().size());
        assertTrue(saved.isPaid());
        assertEquals(PaymentMethod.MOMO, saved.getPayment().method());
        assertEquals(total, saved.getPayment().amountRwf());

        assertEquals(5, second.cylinderRepo().count());
        for (String serial : saved.getCylinderSerials()) {
            assertEquals(CylinderStatus.RESERVED, second.cylinderRepo().findBySerial(serial).orElseThrow().getStatus());
        }
        assertEquals(3, second.inventory().availableStock(CylinderSize.KG12, TODAY));

        // business rules still work on reloaded data: a duplicate phone is refused, the next order gets ORD-0002
        assertThrows(IllegalStateException.class, () -> second.customers().register("Other", "0788123456", 1.0));
        assertEquals("ORD-0002", second.orders().placeOrder("C001", 12, 1, TODAY).getId());
        second.db().close();
    }
}
