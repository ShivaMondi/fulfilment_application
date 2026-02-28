package com.fulfilment.application.monolith.warehouses.domain.usecases;

import com.fulfilment.application.monolith.location.LocationGateway;
import com.fulfilment.application.monolith.warehouses.adapters.database.WarehouseRepository;
import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link CreateWarehouseUseCase}.  Covers all validation
 * branches as well as a happy‑path creation.
 */
@QuarkusTest
public class CreateWarehouseUseCaseTest {

  @Inject
  WarehouseRepository warehouseRepository;

  @Inject
  LocationGateway locationResolver;

  private CreateWarehouseUseCase createWarehouseUseCase;

  @BeforeEach
  @Transactional
  public void setup() {
    createWarehouseUseCase = new CreateWarehouseUseCase(warehouseRepository, locationResolver);
  }

  /**
   * Happy path – warehouse is persisted and timestamp is populated.
   */
  @Test
  @Transactional
  public void testCreateWarehouseSuccessfully() {
    Warehouse warehouse = new Warehouse();
    warehouse.businessUnitCode = "SUCCESS-" + System.currentTimeMillis();
    warehouse.location = "AMSTERDAM-001";
    warehouse.capacity = 20;
    warehouse.stock = 10;

    createWarehouseUseCase.create(warehouse);

    Warehouse saved = warehouseRepository.findByBusinessUnitCode(warehouse.businessUnitCode);
    assertNotNull(saved, "warehouse should be saved");
    assertNotNull(saved.createdAt, "createdAt should be populated");
    assertEquals(warehouse.capacity, saved.capacity);
    assertEquals(warehouse.stock, saved.stock);
    assertEquals(warehouse.location, saved.location);
  }

  /**
   * Parameterized tests for all invalid capacity / stock combinations.
   */
  @ParameterizedTest
  @MethodSource("invalidCapacityScenarios")
  public void testInvalidCapacityScenarios(int capacity, int stock, String location, String expectedError) {
    Warehouse warehouse = new Warehouse();
    warehouse.businessUnitCode = "TC-" + System.currentTimeMillis();
    warehouse.location = location;
    warehouse.capacity = capacity;
    warehouse.stock = stock;

    Exception exception = assertThrows(IllegalArgumentException.class, () -> {
      createWarehouseUseCase.create(warehouse);
    });

    assertTrue(exception.getMessage().contains(expectedError),
        "Expected error to contain: " + expectedError + " but got: " + exception.getMessage());
  }

  private static Stream<Arguments> invalidCapacityScenarios() {
    return Stream.of(
        // capacity, stock, location, expectedError
        Arguments.of(150, 10, "ZWOLLE-001", "exceeds location max capacity"), // capacity > location max (40)
        Arguments.of(30, 50, "ZWOLLE-001", "exceeds warehouse capacity"),     // stock > capacity
        Arguments.of(200, 10, "AMSTERDAM-001", "exceeds location max capacity"), // capacity > 100
        Arguments.of(50, 60, "AMSTERDAM-001", "exceeds warehouse capacity")      // stock > capacity
    );
  }

  /**
   * Ensure invalid locations are rejected.
   */
  @ParameterizedTest
  @MethodSource("invalidLocationScenarios")
  public void testInvalidLocationScenarios(String location, String expectedError) {
    Warehouse warehouse = new Warehouse();
    warehouse.businessUnitCode = "LOC-" + System.currentTimeMillis();
    warehouse.location = location;
    warehouse.capacity = 10;
    warehouse.stock = 5;

    Exception exception = assertThrows(IllegalArgumentException.class, () -> {
      createWarehouseUseCase.create(warehouse);
    });

    assertTrue(exception.getMessage().contains(expectedError));
  }

  private static Stream<Arguments> invalidLocationScenarios() {
    return Stream.of(
        Arguments.of("INVALID-LOC", "not valid"),
        Arguments.of("NONEXISTENT-001", "not valid"),
        Arguments.of("", "not valid")
    );
  }

  /**
   * Business unit code uniqueness must be enforced.
   */
  @ParameterizedTest
  @MethodSource("duplicateBusinessCodeScenarios")
  @Transactional
  public void testDuplicateBusinessUnitCode(String code) {
    String uniqueCode = code + "-" + System.currentTimeMillis();

    Warehouse warehouse1 = new Warehouse();
    warehouse1.businessUnitCode = uniqueCode;
    warehouse1.location = "ZWOLLE-001";
    warehouse1.capacity = 10;
    warehouse1.stock = 5;

    createWarehouseUseCase.create(warehouse1);

    Warehouse warehouse2 = new Warehouse();
    warehouse2.businessUnitCode = uniqueCode;  // duplicate
    warehouse2.location = "AMSTERDAM-001";
    warehouse2.capacity = 20;
    warehouse2.stock = 10;

    Exception exception = assertThrows(IllegalArgumentException.class, () -> {
      createWarehouseUseCase.create(warehouse2);
    });

    assertTrue(exception.getMessage().contains("already exists"));
  }

  private static Stream<Arguments> duplicateBusinessCodeScenarios() {
    return Stream.of(
        Arguments.of("DUP-CODE-001"),
        Arguments.of("DUP-CODE-002"),
        Arguments.of("DUP-CODE-003")
    );
  }
}

