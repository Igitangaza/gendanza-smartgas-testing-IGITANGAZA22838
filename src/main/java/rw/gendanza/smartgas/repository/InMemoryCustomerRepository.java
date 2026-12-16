package rw.gendanza.smartgas.repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import rw.gendanza.smartgas.model.Customer;

public class InMemoryCustomerRepository implements CustomerRepository {
    private final Map<String, Customer> customers = new LinkedHashMap<>();

    @Override
    public void save(Customer customer) {
        customers.put(customer.getId(), customer);
    }

    @Override
    public Optional<Customer> findById(String id) {
        return Optional.ofNullable(customers.get(id));
    }

    @Override
    public Optional<Customer> findByPhone(String phone) {
        return customers.values().stream().filter(c -> c.getPhone().equals(phone)).findFirst();
    }

    @Override
    public List<Customer> findAll() {
        return new ArrayList<>(customers.values());
    }

    @Override
    public int count() {
        return customers.size();
    }
}
