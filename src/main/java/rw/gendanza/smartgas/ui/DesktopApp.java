package rw.gendanza.smartgas.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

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

/**
 * GENDANZA SmartGas 1.0 - desktop window (Java Swing). It uses exactly the same service classes as the
 * console app and the tests; this class only shows them on screen. Errors are shown in a message box (NFR-03).
 * Run: mvn -q compile exec:java -Dexec.mainClass=rw.gendanza.smartgas.ui.DesktopApp
 */
public class DesktopApp {
    private static final Color BRAND = new Color(0, 94, 166);

    // all data is saved in Microsoft SQL Server (same database the console app uses; see database.properties)
    private final Database db = Database.open();
    private final DbCustomerRepository customerRepo = new DbCustomerRepository(db);
    private final DbOrderRepository orderRepo = new DbOrderRepository(db);
    private final DbCylinderRepository cylinderRepo = new DbCylinderRepository(db);
    private final ComplianceService compliance = new ComplianceService(cylinderRepo);
    private final InventoryService inventory = new InventoryService(cylinderRepo, compliance);
    private final BillingService billing = new BillingService(new FakeMoMoGateway());
    private final CustomerService customers = new CustomerService(customerRepo, orderRepo);
    private final OrderService orders = new OrderService(orderRepo, customerRepo, inventory, billing);

    private final DefaultTableModel customerTable = table("ID", "Name", "Phone", "Distance (km)");
    private final DefaultTableModel historyTable = table("Order", "Date", "Item", "Total (RWF)", "Status");
    private final DefaultTableModel orderTable = table("Order", "Customer", "Item", "Total (RWF)", "Status", "Paid");
    private final DefaultTableModel stockTable = table("Size", "Price (RWF)", "Available", "Alert");
    private final JComboBox<String> orderCustomer = new JComboBox<>();
    private final JLabel status = new JLabel(" Ready");
    private JTable customerView;
    private JTable orderView;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                new DesktopApp().show();
            } catch (IllegalStateException e) {    // SQL Server not running: show why instead of crashing (NFR-03)
                JOptionPane.showMessageDialog(null, e.getMessage(), "GENDANZA SmartGas", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
        });
    }

    public DesktopApp() {
        LocalDate today = LocalDate.now();
        if (cylinderRepo.count() == 0) {    // first run only: an empty database gets starting stock
            inventory.restock(CylinderSize.KG6, 60, today.minusMonths(2));
            inventory.restock(CylinderSize.KG12, 40, today.minusMonths(2));
            inventory.restock(CylinderSize.KG15, 15, today.minusMonths(2));
            inventory.restock(CylinderSize.KG6, 3, today.minusMonths(13));   // overdue - try "Run safety check"
        }
    }

    /** Builds the whole window content (separate from show() so it can be created in tests). */
    public JPanel buildContent() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("1. Customers", customersTab());
        tabs.addTab("2. Orders & Payments", ordersTab());
        tabs.addTab("3. Stock & Safety", stockTab());

        JLabel title = new JLabel("  GENDANZA SmartGas 1.0 — LPG orders, billing and safety   (SQL Server: " + db.name() + ")");
        title.setOpaque(true);
        title.setBackground(BRAND);
        title.setForeground(Color.WHITE);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        title.setPreferredSize(new Dimension(100, 40));
        status.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        JPanel root = new JPanel(new BorderLayout());
        root.add(title, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        root.add(status, BorderLayout.SOUTH);
        refreshAll();
        return root;
    }

    private void show() {
        JFrame frame = new JFrame("GENDANZA SmartGas");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(buildContent());
        frame.setSize(980, 620);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    // ---------------------------------------------------------------- tab 1: customers (FR-01)

    private JPanel customersTab() {
        JTextField name = new JTextField(16);
        JTextField phone = new JTextField(11);
        JTextField distance = new JTextField("3", 4);
        JButton register = new JButton("Register customer");
        register.addActionListener(ev -> run(() -> {
            Customer c = customers.register(name.getText(), phone.getText().trim(),
                    Double.parseDouble(distance.getText().trim()));
            name.setText("");
            phone.setText("");
            return "Registered " + c.getId() + " " + c.getName();
        }));

        JPanel form = row(new JLabel("Name:"), name, new JLabel("Phone (07…):"), phone,
                new JLabel("Distance km:"), distance, register);

        customerView = new JTable(customerTable);
        customerView.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        customerView.getSelectionModel().addListSelectionListener(ev -> showHistory());

        JPanel lists = new JPanel(new GridLayout(1, 2, 8, 0));
        lists.add(titled("Customers (click one to see its history)", new JScrollPane(customerView)));
        lists.add(titled("Purchase history", new JScrollPane(new JTable(historyTable))));

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(titled("New customer", form), BorderLayout.NORTH);
        panel.add(lists, BorderLayout.CENTER);
        return panel;
    }

    private void showHistory() {
        historyTable.setRowCount(0);
        int r = customerView.getSelectedRow();
        if (r < 0) {
            return;
        }
        String id = (String) customerTable.getValueAt(r, 0);
        for (Order o : customers.getPurchaseHistory(id)) {
            historyTable.addRow(new Object[] {o.getId(), o.getOrderDate(), o.getQuantity() + " x " + o.getSize(),
                    o.getTotalRwf(), o.getStatus()});
        }
    }

    // ---------------------------------------------------------------- tab 2: orders and payments (FR-02, FR-04)

    private JPanel ordersTab() {
        JComboBox<CylinderSize> size = new JComboBox<>(CylinderSize.values());
        JSpinner quantity = new JSpinner(new SpinnerNumberModel(1, 1, 50, 1));
        JTextArea invoice = new JTextArea(7, 30);
        invoice.setEditable(false);
        invoice.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));

        JButton place = new JButton("Place order");
        place.addActionListener(ev -> run(() -> {
            String customerId = selectedCustomerId();
            CylinderSize s = (CylinderSize) size.getSelectedItem();
            Order o = orders.placeOrder(customerId, s.kg(), (Integer) quantity.getValue(), LocalDate.now());
            long subtotal = billing.subtotal(s, o.getQuantity());
            long discounted = billing.applyBulkDiscount(subtotal, o.getQuantity());
            invoice.setText("INVOICE " + o.getId() + "   customer " + customerId + "\n"
                    + o.getQuantity() + " x " + s + " @ " + s.unitPriceRwf() + " RWF\n"
                    + String.format("Subtotal      %,10d RWF%n", subtotal)
                    + String.format("Discount 5%%  %,10d RWF%n", discounted - subtotal)
                    + String.format("Delivery      %,10d RWF%n", billing.deliveryFee(discounted))
                    + String.format("TOTAL         %,10d RWF%n", o.getTotalRwf())
                    + "Status: " + o.getStatus() + " - select it below and pay");
            return "Order " + o.getId() + " placed";
        }));

        JPanel newOrder = row(new JLabel("Customer:"), orderCustomer, new JLabel("Size:"), size,
                new JLabel("Quantity (1-50):"), quantity, place);

        orderView = new JTable(orderTable);
        orderView.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JButton payMomo = new JButton("Pay with MoMo");
        payMomo.addActionListener(ev -> run(() -> {
            String id = selectedOrderId();
            String phone = JOptionPane.showInputDialog(orderView, "MoMo phone number:",
                    customers.findCustomer(orders.findOrder(id).getCustomerId()).getPhone());
            if (phone == null) {
                return "Payment cancelled";
            }
            Payment p = orders.pay(id, PaymentMethod.MOMO, phone.trim());
            return "MoMo payment of " + p.amountRwf() + " RWF confirmed - " + id + " is CONFIRMED";
        }));
        JButton payCash = new JButton("Pay cash");
        payCash.addActionListener(ev -> run(() -> {
            Payment p = orders.pay(selectedOrderId(), PaymentMethod.CASH, null);
            return "Cash payment of " + p.amountRwf() + " RWF recorded";
        }));
        JButton dispatch = new JButton("Dispatch");
        dispatch.addActionListener(ev -> run(() -> "Order " + orders.changeStatus(selectedOrderId(), OrderStatus.DISPATCHED).getId() + " DISPATCHED"));
        JButton deliver = new JButton("Mark delivered");
        deliver.addActionListener(ev -> run(() -> "Order " + orders.changeStatus(selectedOrderId(), OrderStatus.DELIVERED).getId() + " DELIVERED"));
        JButton cancel = new JButton("Cancel order");
        cancel.addActionListener(ev -> run(() -> "Order " + orders.cancelOrder(selectedOrderId()).getId() + " CANCELLED - stock returned"));

        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.add(titled("New order", newOrder), BorderLayout.CENTER);
        top.add(titled("Invoice", new JScrollPane(invoice)), BorderLayout.EAST);

        JPanel list = new JPanel(new BorderLayout());
        list.add(new JScrollPane(orderView), BorderLayout.CENTER);
        list.add(row(new JLabel("Selected order:"), payMomo, payCash, dispatch, deliver, cancel), BorderLayout.SOUTH);

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(top, BorderLayout.NORTH);
        panel.add(titled("Orders (select one, then use the buttons)", list), BorderLayout.CENTER);
        return panel;
    }

    // ---------------------------------------------------------------- tab 3: stock and safety (FR-03, FR-05)

    private JPanel stockTab() {
        JComboBox<CylinderSize> size = new JComboBox<>(CylinderSize.values());
        JSpinner quantity = new JSpinner(new SpinnerNumberModel(10, 1, 500, 1));
        JButton restock = new JButton("Restock");
        restock.addActionListener(ev -> run(() -> {
            CylinderSize s = (CylinderSize) size.getSelectedItem();
            int added = inventory.restock(s, (Integer) quantity.getValue(), LocalDate.now()).size();
            return "Added " + added + " x " + s;
        }));
        JButton safety = new JButton("Run safety check");
        safety.addActionListener(ev -> run(() -> {
            List<String> blocked = compliance.blockOverdue(LocalDate.now());
            return blocked.isEmpty() ? "Safety check: no overdue cylinders"
                    : "Safety check: BLOCKED " + blocked.size() + " overdue cylinders " + blocked;
        }));

        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(titled("Restock and safety", row(new JLabel("Size:"), size, new JLabel("Quantity (1-500):"),
                quantity, restock, new JLabel("     "), safety)), BorderLayout.NORTH);
        panel.add(titled("Available stock (overdue and blocked cylinders are not counted; LOW below 20)",
                new JScrollPane(new JTable(stockTable))), BorderLayout.CENTER);
        return panel;
    }

    // ---------------------------------------------------------------- helpers

    /** Runs one user action: success text goes to the status bar, any error to a message box. */
    private void run(Supplier<String> action) {
        try {
            status.setForeground(new Color(0, 120, 0));
            status.setText(" " + action.get());
        } catch (RuntimeException e) {
            status.setForeground(Color.RED);
            status.setText(" ERROR: " + e.getMessage());
            JOptionPane.showMessageDialog(null, e.getMessage(), "ERROR", JOptionPane.ERROR_MESSAGE);
        }
        refreshAll();
    }

    private void refreshAll() {
        LocalDate today = LocalDate.now();
        Object keep = orderCustomer.getSelectedItem();
        customerTable.setRowCount(0);
        orderCustomer.removeAllItems();
        for (Customer c : customers.allCustomers()) {
            customerTable.addRow(new Object[] {c.getId(), c.getName(), c.getPhone(), c.getDistanceKm()});
            orderCustomer.addItem(c.getId() + " - " + c.getName());
        }
        if (keep != null) {
            orderCustomer.setSelectedItem(keep);
        }
        orderTable.setRowCount(0);
        for (Order o : orderRepo.findAll()) {
            orderTable.addRow(new Object[] {o.getId(), o.getCustomerId(), o.getQuantity() + " x " + o.getSize(),
                    o.getTotalRwf(), o.getStatus(), o.isPaid() ? o.getPayment().method() : "no"});
        }
        stockTable.setRowCount(0);
        for (CylinderSize s : CylinderSize.values()) {
            stockTable.addRow(new Object[] {s, s.unitPriceRwf(), inventory.availableStock(s, today),
                    inventory.isLowStock(s, today) ? "LOW STOCK" : "OK"});
        }
        if (customerView != null) {
            showHistory();
        }
    }

    private String selectedCustomerId() {
        Object item = orderCustomer.getSelectedItem();
        if (item == null) {
            throw new IllegalArgumentException("Register a customer first (tab 1)");
        }
        return item.toString().split(" - ")[0];
    }

    private String selectedOrderId() {
        int r = orderView.getSelectedRow();
        if (r < 0) {
            throw new IllegalArgumentException("Select an order in the list first");
        }
        return (String) orderTable.getValueAt(r, 0);
    }

    private static DefaultTableModel table(String... columns) {
        return new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static JPanel row(java.awt.Component... parts) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        for (java.awt.Component c : parts) {
            p.add(c);
        }
        return p;
    }

    private static JPanel titled(String title, java.awt.Component content) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder(title));
        p.add(content, BorderLayout.CENTER);
        return p;
    }
}
