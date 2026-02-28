package com.fulfilment.application.monolith.warehouses.adapters.database;

import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import com.fulfilment.application.monolith.warehouses.domain.ports.WarehouseStore;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class WarehouseRepository implements WarehouseStore, PanacheRepository<DbWarehouse> {

  @Override
  public List<Warehouse> getAll() {
    return this.listAll().stream().map(DbWarehouse::toWarehouse).toList();
  }

  @Override
  public void create(Warehouse warehouse) {
    DbWarehouse dbWarehouse = new DbWarehouse();
    dbWarehouse.businessUnitCode = warehouse.businessUnitCode;
    dbWarehouse.location = warehouse.location;
    dbWarehouse.capacity = warehouse.capacity;
    dbWarehouse.stock = warehouse.stock;
    dbWarehouse.createdAt = warehouse.createdAt;
    dbWarehouse.archivedAt = warehouse.archivedAt;
    
    this.persist(dbWarehouse);
  }

  @Override
  public void update(Warehouse warehouse) {
    // Load the managed entity so that Hibernate can perform optimistic locking
    DbWarehouse dbWarehouse = find("businessUnitCode", warehouse.businessUnitCode)
        .firstResult();
    if (dbWarehouse == null) {
      // nothing to update; caller may rely on this being no-op
      return;
    }

    dbWarehouse.location = warehouse.location;
    dbWarehouse.capacity = warehouse.capacity;
    dbWarehouse.stock = warehouse.stock;
    dbWarehouse.archivedAt = warehouse.archivedAt;
    // entity is managed; changes will be flushed automatically when the
    // surrounding transaction commits. The @Version field on DbWarehouse
    // ensures an OptimisticLockException is thrown if another transaction
    // updated the row first.
  }

  @Override
  public void remove(Warehouse warehouse) {
    // remove by business unit code if it exists
    DbWarehouse dbWarehouse = find("businessUnitCode", warehouse.businessUnitCode)
        .firstResult();
    if (dbWarehouse != null) {
      delete(dbWarehouse);
    }
  }

  @Override
  public Warehouse findByBusinessUnitCode(String buCode) {
    DbWarehouse dbWarehouse = find("businessUnitCode", buCode).firstResult();
    return dbWarehouse != null ? dbWarehouse.toWarehouse() : null;
  }

  @Override
  public List<Warehouse> findAllExcArchiWarehouse() {
    return list("archivedAt is null")                // Panache query
           .stream()
           .map(DbWarehouse::toWarehouse)
           .toList();
  }
  
}
