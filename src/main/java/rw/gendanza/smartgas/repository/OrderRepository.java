package rw.gendanza.smartgas.repository;

import java.util.List;
import java.util.Optional;

import rw.gendanza.smartgas.model.Order;

/** Storage for orders. DbOrderRepository saves to SQL Server; InMemoryOrderRepository is used by the unit tests. */
public interface OrderRepository {
    void save(Order order);

    Optional<Order> findById(String id);

    List<Order> findByCustomer(String customerId);

    List<Order> findAll();

    int count();
}
