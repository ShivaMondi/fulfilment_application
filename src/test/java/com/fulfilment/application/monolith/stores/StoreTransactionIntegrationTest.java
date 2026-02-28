package com.fulfilment.application.monolith.stores;

import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.transaction.Transactional.TxType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration-style tests that exercise JPA transactions directly.
 * <p>
 * The existing {@link StoreResourceTest} covers the HTTP endpoints and
 * event wiring; this class focuses on the behaviour of the persistence
 * layer when used inside transactions.  These sorts of tests are useful
 * for detecting rollback behaviour, database constraints and other
 * transaction semantics.
 */
@QuarkusTest
public class StoreTransactionIntegrationTest {

  @BeforeEach
  @Transactional
  public void cleanup() {
    Store.deleteAll();
  }

  /**
   * Ensure that a transaction which throws an exception is rolled back and
   * no entity is left persisted in the database.
   */
  @Test
  public void testTransactionRollbackDoesNotPersist() {
    try {
      performFailingTransaction();
    } catch (RuntimeException e) {
      // expected
    }

    Store found = Store.find("name", "ROLLBACK-TEST").firstResult();
    assertNull(found, "Rolled back store should not exist in the database");
  }

  @Transactional
  void performFailingTransaction() {
    Store store = new Store();
    store.name = "ROLLBACK-TEST";
    store.quantityProductsInStock = 5;
    store.persist();

    // force a rollback by throwing
    throw new RuntimeException("simulated failure");
  }

  /**
   * Verify that the database unique constraint on the name column is enforced
   * at flush-time.  Panache throws a generic exception so we simply assert
   * that something blows up when attempting to insert a duplicate.
   */
  @Test
  @Transactional
  public void testUniqueNameConstraint() {
    Store first = new Store();
    first.name = "DUPLICATE";
    first.quantityProductsInStock = 1;
    first.persist();

    Store second = new Store();
    second.name = "DUPLICATE";
    second.quantityProductsInStock = 2;

    assertThrows(Exception.class, () -> {
      second.persist();
      // flush to make sure the constraint violation is triggered immediately
      Store.flush();
    });
  }

  /**
   * Transaction propagation test: a nested transaction with REQUIRES_NEW
   * should commit independently of the outer transaction.  We use this to
   * demonstrate that the inner store is persisted even if the outer
   * transaction rolls back.
   */
  @Test
  public void testRequiresNewTransactionCommitsIndependently() {
    try {
      outerTransaction();
    } catch (RuntimeException expected) {
    }

    // outer transaction rolled back so only the inner one should exist
    Store outer = Store.find("name", "OUTER").firstResult();
    Store inner = Store.find("name", "INNER").firstResult();

    assertNull(outer, "Outer store should have been rolled back");
    assertNotNull(inner, "Inner store created in REQUIRES_NEW should have committed");
  }

  @Transactional
  void outerTransaction() {
    Store outer = new Store();
    outer.name = "OUTER";
    outer.quantityProductsInStock = 1;
    outer.persist();

    innerTransaction();

    // force rollback of the outer transaction
    throw new RuntimeException("outer failure");
  }

  @Transactional(TxType.REQUIRES_NEW)
  void innerTransaction() {
    Store inner = new Store();
    inner.name = "INNER";
    inner.quantityProductsInStock = 2;
    inner.persist();
  }
}
