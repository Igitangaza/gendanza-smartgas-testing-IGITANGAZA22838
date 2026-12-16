package rw.gendanza.smartgas.repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import rw.gendanza.smartgas.model.Cylinder;
import rw.gendanza.smartgas.model.CylinderSize;

public class InMemoryCylinderRepository implements CylinderRepository {
    private final Map<String, Cylinder> cylinders = new LinkedHashMap<>();

    @Override
    public void save(Cylinder cylinder) {
        cylinders.put(cylinder.getSerial(), cylinder);
    }

    @Override
    public Optional<Cylinder> findBySerial(String serial) {
        return Optional.ofNullable(cylinders.get(serial));
    }

    @Override
    public List<Cylinder> findBySize(CylinderSize size) {
        return cylinders.values().stream().filter(c -> c.getSize() == size).toList();
    }

    @Override
    public List<Cylinder> findAll() {
        return new ArrayList<>(cylinders.values());
    }

    @Override
    public int count() {
        return cylinders.size();
    }
}
