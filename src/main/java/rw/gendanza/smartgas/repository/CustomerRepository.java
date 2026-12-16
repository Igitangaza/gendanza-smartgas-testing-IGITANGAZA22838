package rw.gendanza.smartgas.repository;

import java.util.List;
import java.util.Optional;

import rw.gendanza.smartgas.model.Customer;

/** Storage for customers. DbCustomerRepository saves to SQL Server; InMemoryCustomerRepository is used by the unit tests. */
public interface CustomerRepository {
    void save(Customer customer);

    Optional<Customer> findById(String id);

    Optional<Customer> findByPhone(String phone);

    List<Customer> findAll();

    int count();
}
