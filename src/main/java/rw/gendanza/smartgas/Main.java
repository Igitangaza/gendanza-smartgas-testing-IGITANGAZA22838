package rw.gendanza.smartgas;

import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;

import rw.gendanza.smartgas.model.Customer;
import rw.gendanza.smartgas.model.CylinderSize;
import rw.gendanza.smartgas.model.Order;
import rw.gendanza.smartgas.model.OrderStatus;
import rw.gendanza.smartgas.model.Payment;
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

/** GENDANZA SmartGas 1.0 - console menu (SRS 3.1). Failures print "ERROR: <reason>" and never crash (NFR-03). */
public class Main {
    private final Scanner in;
    private final CustomerService customerService;
    private final OrderService orderService;
    private final InventoryService inventoryService;
    private final ComplianceService complianceService;
    private final Database db;

    public Main(Scanner in) {
        this.in = in;
        db = Database.open();    // Microsoft SQL Server, settings in database.properties
        var customers = new DbCustomerRepository(db);
        var orders = new DbOrderRepository(db);
        var cylinders = new DbCylinderRepository(db);
        complianceService = new ComplianceService(cylinders);
        inventoryService = new InventoryService(cylinders, complianceService);
        BillingService billing = new BillingService(new FakeMoMoGateway());
        customerService = new CustomerService(customers, orders);
        orderService = new OrderService(orders, customers, inventoryService, billing);
        if (cylinders.count() == 0) {
            seedStock();    // first run only: an empty database gets starting stock
        }
    }

    public static void main(String[] args) {
        Main app;
        try {
            app = new Main(new Scanner(System.in));
        } catch (IllegalStateException e) {    // SQL Server not running: clear message instead of a crash (NFR-03)
            System.out.println("ERROR: " + e.getMessage());
            return;
        }
        app.run();
    }

    private void seedStock() {
        LocalDate today = LocalDate.now();
        inventoryService.restock(CylinderSize.KG6, 60, today.minusMonths(2));
        inventoryService.restock(CylinderSize.KG12, 40, today.minusMonths(2));
        inventoryService.restock(CylinderSize.KG15, 15, today.minusMonths(2));
        // three old 6 kg cylinders whose inspection is overdue - try menu 8 (Safety check)
        inventoryService.restock(CylinderSize.KG6, 3, today.minusMonths(13));
    }

    public void run() {
        System.out.println("=== GENDANZA SmartGas 1.0 === (SQL Server database: " + db.name() + ")");
        while (true) {
            printMenu();
            String choice = ask("Choose");
            if (choice == null || choice.equals("0")) {
                db.close();
                System.out.println("Goodbye. Your data is saved in SQL Server, database " + db.name());
                return;
            }
            try {
                handle(choice);
            } catch (RuntimeException e) {
                System.out.println("ERROR: " + e.getMessage());
            }
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("1 Register customer   2 Place order        3 Pay");
        System.out.println("4 Change status       5 Cancel             6 Restock");
        System.out.println("7 Safety check        8 Stock levels       9 Customer history   0 Exit");
    }

    private void handle(String choice) {
        LocalDate today = LocalDate.now();
        switch (choice) {
            case "1" -> {
                Customer c = customerService.register(ask("Name"), ask("Phone (07XXXXXXXX)"),
                        Double.parseDouble(ask("Distance from depot (km)")));
                System.out.println("Registered " + c);
            }
            case "2" -> {
                String customerId = ask("Customer ID (e.g. C001)");
                int sizeKg = Integer.parseInt(ask("Size (6/12/15 kg)"));
                int quantity = Integer.parseInt(ask("Quantity (1-50)"));
                long start = System.nanoTime();    // NFR-01: time only the order itself, not the typing (ST-06)
                Order o = orderService.placeOrder(customerId, sizeKg, quantity, today);
                long elapsedMs = (System.nanoTime() - start) / 1_000_000;
                printInvoice(o);
                System.out.println("Time     : " + elapsedMs + " ms to place the order (NFR-01 limit: under 300 ms)");
            }
            case "3" -> {
                String orderId = ask("Order ID (e.g. ORD-0001)");
                PaymentMethod method = PaymentMethod.valueOf(ask("Method (MOMO/CASH)").toUpperCase());
                String phone = method == PaymentMethod.MOMO ? ask("MoMo phone") : null;
                Payment p = orderService.pay(orderId, method, phone);
                System.out.println("Paid " + p.amountRwf() + " RWF by " + p.method() + ". Order is now CONFIRMED.");
            }
            case "4" -> {
                Order o = orderService.changeStatus(ask("Order ID"),
                        OrderStatus.valueOf(ask("New status (CONFIRMED/DISPATCHED/DELIVERED)").toUpperCase()));
                System.out.println("Order is now: " + o);
            }
            case "5" -> System.out.println("Cancelled: " + orderService.cancelOrder(ask("Order ID")));
            case "6" -> {
                CylinderSize size = CylinderSize.fromKg(Integer.parseInt(ask("Size (6/12/15 kg)")));
                int added = inventoryService.restock(size, Integer.parseInt(ask("Quantity (1-500)")), today).size();
                System.out.println("Added " + added + " x " + size + ". Available now: "
                        + inventoryService.availableStock(size, today));
            }
            case "7" -> {
                List<String> blocked = complianceService.blockOverdue(today);
                System.out.println(blocked.isEmpty() ? "No overdue cylinders." : "Blocked (inspection overdue): " + blocked);
            }
            case "8" -> {
                for (CylinderSize size : CylinderSize.values()) {
                    System.out.println("  " + size + ": " + inventoryService.availableStock(size, today)
                            + (inventoryService.isLowStock(size, today) ? "  LOW STOCK" : ""));
                }
            }
            case "9" -> customerService.getPurchaseHistory(ask("Customer ID")).forEach(o -> System.out.println("  " + o));
            default -> System.out.println("ERROR: choose a number from the menu");
        }
    }

    private void printInvoice(Order o) {
        System.out.println("----- INVOICE " + o.getId() + " -----");
        System.out.println("Customer : " + o.getCustomerId());
        System.out.println("Item     : " + o.getQuantity() + " x " + o.getSize() + " @ " + o.getSize().unitPriceRwf() + " RWF");
        System.out.println("Total    : " + o.getTotalRwf() + " RWF (discount and delivery included)");
        System.out.println("Status   : " + o.getStatus() + " - pay with option 3");
    }

    private String ask(String label) {
        System.out.print(label + ": ");
        return in.hasNextLine() ? in.nextLine().trim() : null;
    }
}
