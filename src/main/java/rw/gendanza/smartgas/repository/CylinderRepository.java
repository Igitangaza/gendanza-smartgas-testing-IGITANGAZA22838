package rw.gendanza.smartgas.repository;

import java.util.List;
import java.util.Optional;

import rw.gendanza.smartgas.model.Cylinder;
import rw.gendanza.smartgas.model.CylinderSize;

/** Storage for physical cylinders. DbCylinderRepository saves to SQL Server; InMemoryCylinderRepository is used by the unit tests. */
public interface CylinderRepository {
    void save(Cylinder cylinder);

    Optional<Cylinder> findBySerial(String serial);

    List<Cylinder> findBySize(CylinderSize size);

    List<Cylinder> findAll();

    int count();
}
