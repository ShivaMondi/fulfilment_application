package com.fulfilment.application.monolith.stores;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.mockito.InjectMock;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

import org.mockito.ArgumentCaptor;

@QuarkusTest
public class StoreEventObserverTest {

  @Inject
  StoreEventObserver storeEventObserver;

  @InjectMock
  LegacyStoreManagerGateway legacyGateway;

  private Store testStore;

  @BeforeEach
  @Transactional
  public void setup() {
    Store.deleteAll();
    
    testStore = new Store();
    testStore.name = "Test Store";
    testStore.quantityProductsInStock = 100;
  }

  @Test
  public void testStoreCreatedEventCallsLegacyGateway() throws InterruptedException {
    Mockito.reset(legacyGateway);

    StoreCreatedEvent event = new StoreCreatedEvent(testStore);
    storeEventObserver.onStoreCreated(event);
    
    Thread.sleep(100);
    
    verify(legacyGateway, times(1)).createStoreOnLegacySystem(any(Store.class));
  }

  @Test
  public void testStoreUpdatedEventCallsLegacyGateway() throws InterruptedException {
    Mockito.reset(legacyGateway);

    StoreUpdatedEvent event = new StoreUpdatedEvent(testStore);
    storeEventObserver.onStoreUpdated(event);
    
    Thread.sleep(100);
    
    verify(legacyGateway, times(1)).updateStoreOnLegacySystem(any(Store.class));
  }

  @Test
  @Transactional
  public void testStoreCreatedWithPersistedStoreHasId() {
    // persist assigns an ID, which is logged by the observer
    Mockito.reset(legacyGateway);
    testStore.persist();

    assertNotNull(testStore.id, "ID should have been generated after persist");

    StoreCreatedEvent event = new StoreCreatedEvent(testStore);
    storeEventObserver.onStoreCreated(event);

    ArgumentCaptor<Store> captor = ArgumentCaptor.forClass(Store.class);
    verify(legacyGateway, timeout(200).times(1)).createStoreOnLegacySystem(captor.capture());
    assertSame(testStore, captor.getValue(), "Observer should forward persisted instance");
  }

  @Test
  public void testStoreCreatedPassesExactStoreInstance() {
    Mockito.reset(legacyGateway);
    ArgumentCaptor<Store> captor = ArgumentCaptor.forClass(Store.class);

    StoreCreatedEvent event = new StoreCreatedEvent(testStore);
    storeEventObserver.onStoreCreated(event);

    verify(legacyGateway, timeout(200).times(1)).createStoreOnLegacySystem(captor.capture());
    assertSame(testStore, captor.getValue(), "Observer should pass the same store instance to the gateway");
  }

  @Test
  public void testStoreUpdatedDoesNotCallCreate() {
    Mockito.reset(legacyGateway);

    StoreUpdatedEvent event = new StoreUpdatedEvent(testStore);
    storeEventObserver.onStoreUpdated(event);

    verify(legacyGateway, never()).createStoreOnLegacySystem(any());
    verify(legacyGateway, timeout(200).times(1)).updateStoreOnLegacySystem(any());
  }

  @Test
  public void testNullStoreInCreateThrows() {
    assertThrows(NullPointerException.class, () -> {
      storeEventObserver.onStoreCreated(new StoreCreatedEvent(null));
    });
  }

  @Test
  public void testNullStoreInUpdateThrows() {
    assertThrows(NullPointerException.class, () -> {
      storeEventObserver.onStoreUpdated(new StoreUpdatedEvent(null));
    });
  }

  @Test
  public void testGatewayExceptionPropagatesForCreate() {
    Mockito.reset(legacyGateway);
    doThrow(new RuntimeException("legacy failure")).when(legacyGateway).createStoreOnLegacySystem(any());

    StoreCreatedEvent event = new StoreCreatedEvent(testStore);
    RuntimeException ex = assertThrows(RuntimeException.class, () -> storeEventObserver.onStoreCreated(event));
    assertEquals("legacy failure", ex.getMessage());
  }

  @Test
  public void testGatewayExceptionPropagatesForUpdate() {
    Mockito.reset(legacyGateway);
    doThrow(new RuntimeException("legacy fail")).when(legacyGateway).updateStoreOnLegacySystem(any());

    StoreUpdatedEvent event = new StoreUpdatedEvent(testStore);
    RuntimeException ex = assertThrows(RuntimeException.class, () -> storeEventObserver.onStoreUpdated(event));
    assertEquals("legacy fail", ex.getMessage());
  }
}
