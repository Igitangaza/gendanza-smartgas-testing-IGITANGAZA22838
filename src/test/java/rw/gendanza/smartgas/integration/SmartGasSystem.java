package rw.gendanza.smartgas.integration;

import static org.mockito.Mockito.mock;

import rw.gendanza.smartgas.payment.PaymentGateway;
import rw.gendanza.smartgas.repository.InMemoryCustomerRepository;
import rw.gendanza.smartgas.repository.InMemoryCylinderRepository;
import rw.gendanza.smartgas.repository.InMemoryOrderRepository;
import rw.gendanza.smartgas.service.BillingService;
import rw.gendanza.smartgas.service.ComplianceService;
import rw.gendanza.smartgas.service.CustomerService;
import rw.gendanza.smartgas.service.InventoryService;
import rw.gendanza.smartgas.service.OrderService;

/**
 * Wires the REAL services together exactly like Main does, for integration testing.
 * Only the external MoMo gateway is replaced by a Mockito mock (it cannot be called in a test).
 */
class SmartGasSystem {
    final InMemoryCustomerRepository customerRepo = new InMemoryCustomerRepository();
    final InMemoryOrderRepository orderRepo = new InMemoryOrderRepository();
    final InMemoryCylinderRepository cylinderRepo = new InMemoryCylinderRepository();
    final PaymentGateway gateway = mock(PaymentGateway.class);

    final ComplianceService compliance = new ComplianceService(cylinderRepo);
    final InventoryService inventory = new InventoryService(cylinderRepo, compliance);
    final BillingService billing = new BillingService(gateway);
    final CustomerService customers = new CustomerService(customerRepo, orderRepo);
    final OrderService orders = new OrderService(orderRepo, customerRepo, inventory, billing);
}
