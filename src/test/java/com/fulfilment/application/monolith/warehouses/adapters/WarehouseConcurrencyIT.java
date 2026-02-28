package com.fulfilment.application.monolith.warehouses.adapters;

import com.fulfilment.application.monolith.location.LocationGateway;
import com.fulfilment.application.monolith.warehouses.adapters.database.DbWarehouse;
import com.fulfilment.application.monolith.warehouses.adapters.database.WarehouseRepository;
import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import com.fulfilment.application.monolith.warehouses.domain.usecases.ArchiveWarehouseUseCase;
import com.fulfilment.application.monolith.warehouses.domain.usecases.CreateWarehouseUseCase;
import com.fulfilment.application.monolith.warehouses.domain.usecases.ReplaceWarehouseUseCase;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.transaction.Transactional.TxType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests specifically exercising concurrent operations against a real
 * database.  Because the class name ends with `IT` the tests are not run by
 * default (they are run explicitly via `-Dtest=...`).
 *
 * Scenarios covered:
 *   * two threads updating stock at the same time
 *   * archive vs update conflicts
 *   * replace vs replace conflicts
 *   * archive vs replace conflicts
 *   * two threads trying to create a warehouse with the same business unit
 *     code concurrently (unique constraint behavior)
 */
@QuarkusTest
public class WarehouseConcurrencyIT {

  @Inject
  WarehouseRepository warehouseRepository;

  @Inject
  ArchiveWarehouseUseCase archiveWarehouseUseCase;

  @Inject
  ReplaceWarehouseUseCase replaceWarehouseUseCase;

  @Inject
  EntityManager em;

  @BeforeEach
  @Transactional
  public void setup() {
    em.createQuery("DELETE FROM DbWarehouse").executeUpdate();
  }

  @Test
  public void testConcurrentStockUpdates() throws InterruptedException {
    String code = createWarehouseInNewTransaction("STOCK-CONCURRENT-001", "AMSTERDAM-001", 100, 10);

    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch startLatch = new CountDownLatch(1);
    CountDownLatch finishLatch = new CountDownLatch(2);

    AtomicBoolean thread1Success = new AtomicBoolean(false);
    AtomicBoolean thread2Success = new AtomicBoolean(false);
    AtomicBoolean exceptionCaught = new AtomicBoolean(false);

    executor.submit(() -> {
      try {
        startLatch.await();
        updateStockInNewTransaction(code, 20);
        thread1Success.set(true);
      } catch (Exception e) {
        exceptionCaught.set(true);
      } finally {
        finishLatch.countDown();
      }
    });

    executor.submit(() -> {
      try {
        startLatch.await();
        updateStockInNewTransaction(code, 30);
        thread2Success.set(true);
      } catch (Exception e) {
        exceptionCaught.set(true);
      } finally {
        finishLatch.countDown();
      }
    });

    startLatch.countDown();
    finishLatch.await(10, TimeUnit.SECONDS);
    executor.shutdown();

    Warehouse finalWarehouse = warehouseRepository.findByBusinessUnitCode(code);
    boolean onlyOneSucceeded = (thread1Success.get() && !thread2Success.get()) ||
                                (!thread1Success.get() && thread2Success.get());

    assertTrue(onlyOneSucceeded || exceptionCaught.get(),
        "Expected only one update to win or an exception. " +
            "State after concurrent updates: stock=" + finalWarehouse.stock);
  }

  @Test
  public void testConcurrentArchiveAndStockUpdate() throws InterruptedException {
    String code = createWarehouseInNewTransaction("CONCURRENT-ARCHIVE-IT001", "AMSTERDAM-001", 100, 50);

    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch startLatch = new CountDownLatch(1);
    CountDownLatch finishLatch = new CountDownLatch(2);

    AtomicBoolean archiveSuccess = new AtomicBoolean(false);
    AtomicBoolean updateSuccess = new AtomicBoolean(false);
    AtomicBoolean exceptionCaught = new AtomicBoolean(false);

    executor.submit(() -> {
      try {
        startLatch.await();
        archiveWarehouseInNewTransaction(code);
        archiveSuccess.set(true);
      } catch (Exception e) {
        exceptionCaught.set(true);
      } finally {
        finishLatch.countDown();
      }
    });

    executor.submit(() -> {
      try {
        startLatch.await();
        updateStockInNewTransaction(code, 75);
        updateSuccess.set(true);
      } catch (Exception e) {
        exceptionCaught.set(true);
      } finally {
        finishLatch.countDown();
      }
    });

    startLatch.countDown();
    finishLatch.await(10, TimeUnit.SECONDS);
    executor.shutdown();

    Warehouse finalWarehouse = warehouseRepository.findByBusinessUnitCode(code);
    boolean bothChangesApplied = finalWarehouse.archivedAt != null && finalWarehouse.stock == 75;

    assertTrue(bothChangesApplied || exceptionCaught.get(),
        "Expected either both changes applied or an exception. " +
            "Final state: archivedAt=" + finalWarehouse.archivedAt +
            ", stock=" + finalWarehouse.stock);

    if (!exceptionCaught.get()) {
      assertNotNull(finalWarehouse.archivedAt);
      assertEquals(75, finalWarehouse.stock);
    }
  }

  @Test
  public void testConcurrentReplaceOperations() throws InterruptedException {
    String code = createWarehouseInNewTransaction("CONCURRENT-REPLACE-IT001", "AMSTERDAM-001", 100, 50);

    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch startLatch = new CountDownLatch(1);
    CountDownLatch finishLatch = new CountDownLatch(2);

    AtomicBoolean thread1Success = new AtomicBoolean(false);
    AtomicBoolean thread2Success = new AtomicBoolean(false);
    AtomicBoolean exceptionCaught = new AtomicBoolean(false);
    AtomicReference<Exception> caughtException = new AtomicReference<>();

    executor.submit(() -> {
      try {
        startLatch.await();
        replaceWarehouseInNewTransaction(code, "ZWOLLE-001", 80, 40);
        thread1Success.set(true);
      } catch (Exception e) {
        exceptionCaught.set(true);
        caughtException.set(e);
      } finally {
        finishLatch.countDown();
      }
    });

    executor.submit(() -> {
      try {
        startLatch.await();
        replaceWarehouseInNewTransaction(code, "TILBURG-001", 90, 45);
        thread2Success.set(true);
      } catch (Exception e) {
        exceptionCaught.set(true);
        caughtException.set(e);
      } finally {
        finishLatch.countDown();
      }
    });

    startLatch.countDown();
    finishLatch.await(10, TimeUnit.SECONDS);
    executor.shutdown();

    Warehouse finalWarehouse = warehouseRepository.findByBusinessUnitCode(code);

    boolean onlyOneSucceeded = (thread1Success.get() && !thread2Success.get()) ||
                                (!thread1Success.get() && thread2Success.get());

    assertTrue(onlyOneSucceeded || exceptionCaught.get(),
        "Expected only one replace to succeed or an exception. " +
            "Final state: location=" + finalWarehouse.location +
            ", capacity=" + finalWarehouse.capacity + ", stock=" + finalWarehouse.stock);

    if (!exceptionCaught.get()) {
      boolean matches1 = "ZWOLLE-001".equals(finalWarehouse.location) &&
                         finalWarehouse.capacity == 80 && finalWarehouse.stock == 40;
      boolean matches2 = "TILBURG-001".equals(finalWarehouse.location) &&
                         finalWarehouse.capacity == 90 && finalWarehouse.stock == 45;
      assertTrue(matches1 || matches2,
          "Final state should match exactly one thread's update");
    }
  }

  @Test
  public void testConcurrentArchiveAndReplace() throws InterruptedException {
    String code = createWarehouseInNewTransaction("CONCURRENT-ARCHIVE-REPLACE-IT001", "AMSTERDAM-001", 100, 20);

    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch startLatch = new CountDownLatch(1);
    CountDownLatch finishLatch = new CountDownLatch(2);

    AtomicBoolean archiveSuccess = new AtomicBoolean(false);
    AtomicBoolean replaceSuccess = new AtomicBoolean(false);
    AtomicBoolean exceptionCaught = new AtomicBoolean(false);

    executor.submit(() -> {
      try {
        startLatch.await();
        archiveWarehouseInNewTransaction(code);
        archiveSuccess.set(true);
      } catch (Exception e) {
        exceptionCaught.set(true);
      } finally {
        finishLatch.countDown();
      }
    });

    executor.submit(() -> {
      try {
        startLatch.await();
        replaceWarehouseInNewTransaction(code, "ZWOLLE-001", 50, 25);
        replaceSuccess.set(true);
      } catch (Exception e) {
        exceptionCaught.set(true);
      } finally {
        finishLatch.countDown();
      }
    });

    startLatch.countDown();
    finishLatch.await(10, TimeUnit.SECONDS);
    executor.shutdown();

    Warehouse finalWarehouse = warehouseRepository.findByBusinessUnitCode(code);
    boolean archiveApplied = finalWarehouse.archivedAt != null;

    assertTrue(archiveApplied || exceptionCaught.get(),
        "Either archive should be applied or an exception thrown. " +
            "Final state: archivedAt=" + finalWarehouse.archivedAt +
            ", location=" + finalWarehouse.location);
  }

  @Test
  public void testConcurrentCreateSameBusinessUnitFails() throws InterruptedException {
    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch startLatch = new CountDownLatch(1);
    CountDownLatch finishLatch = new CountDownLatch(2);

    AtomicBoolean exceptionCaught = new AtomicBoolean(false);

    executor.submit(() -> {
      try {
        startLatch.await();
        createWarehouseInNewTransaction("DUP-001", "AMSTERDAM-001", 50, 5);
      } catch (Exception e) {
        exceptionCaught.set(true);
      } finally {
        finishLatch.countDown();
      }
    });

    executor.submit(() -> {
      try {
        startLatch.await();
        createWarehouseInNewTransaction("DUP-001", "ZWOLLE-001", 40, 3);
      } catch (Exception e) {
        exceptionCaught.set(true);
      } finally {
        finishLatch.countDown();
      }
    });

    startLatch.countDown();
    finishLatch.await(10, TimeUnit.SECONDS);
    executor.shutdown();

    // only one record should exist
    Warehouse found = warehouseRepository.findByBusinessUnitCode("DUP-001");
    assertNotNull(found, "At least one creation should succeed");
    assertTrue(exceptionCaught.get(),
        "One of the concurrent creates should have thrown a constraint violation");
  }

  // helpers

  @Transactional(TxType.REQUIRES_NEW)
  void updateStockInNewTransaction(String code, int newStock) {
    Warehouse w = warehouseRepository.findByBusinessUnitCode(code);
    w.stock = newStock;
    warehouseRepository.update(w);
  }

  @Transactional(TxType.REQUIRES_NEW)
  void archiveWarehouseInNewTransaction(String code) {
    Warehouse w = warehouseRepository.findByBusinessUnitCode(code);
    archiveWarehouseUseCase.archive(w);
  }

  @Transactional(TxType.REQUIRES_NEW)
  void replaceWarehouseInNewTransaction(String code, String location, int capacity, int stock) {
    Warehouse w = new Warehouse();
    w.businessUnitCode = code;
    w.location = location;
    w.capacity = capacity;
    w.stock = stock;
    replaceWarehouseUseCase.replace(w);
  }

  @Transactional(TxType.REQUIRES_NEW)
  String createWarehouseInNewTransaction(String code, String location, int capacity, int stock) {
    Warehouse w = new Warehouse();
    w.businessUnitCode = code;
    w.location = location;
    w.capacity = capacity;
    w.stock = stock;
    w.createdAt = LocalDateTime.now();
    warehouseRepository.create(w);
    return code;
  }
}
