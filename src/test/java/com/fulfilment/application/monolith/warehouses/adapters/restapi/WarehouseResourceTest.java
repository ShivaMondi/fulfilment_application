package com.fulfilment.application.monolith.warehouses.adapters.restapi;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse; // domain model

import com.fulfilment.application.monolith.warehouses.domain.ports.ArchiveWarehouseOperation;
import com.fulfilment.application.monolith.warehouses.domain.ports.CreateWarehouseOperation;
import com.fulfilment.application.monolith.warehouses.domain.ports.ReplaceWarehouseOperation;
import com.fulfilment.application.monolith.warehouses.adapters.database.WarehouseRepository;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.mockito.InjectMock;

/**
 * Unit-style tests for {@link WarehouseResourceImpl}.  Most behaviour is exercised
 * via REST calls so that JAX-RS exception mapping is exercised as well.
 */
@QuarkusTest
public class WarehouseResourceTest {

  @InjectMock
  WarehouseRepository warehouseRepository;

  @InjectMock
  CreateWarehouseOperation createWarehouseOperation;

  @InjectMock
  ArchiveWarehouseOperation archiveWarehouseOperation;

  @InjectMock
  ReplaceWarehouseOperation replaceWarehouseOperation;

  @BeforeEach
  public void resetMocks() {
    Mockito.reset(warehouseRepository, createWarehouseOperation, archiveWarehouseOperation, replaceWarehouseOperation);
  }

  private Warehouse domain(String code, String location, int capacity, int stock) {
    Warehouse w = new Warehouse();
    w.businessUnitCode = code;
    w.location = location;
    w.capacity = capacity;
    w.stock = stock;
    return w;
  }

  @Test
  public void listAll_whenNoWarehouses_returnsEmptyArray() {
    Mockito.when(warehouseRepository.getAll()).thenReturn(List.of());

    given()
        .when().get("/warehouse")
        .then()
        .statusCode(200)
        .body("size()", is(0));
  }

  @Test
  public void listAll_whenSomeWarehouses_returnsThem() {
    Warehouse w1 = domain("A","loc1",5,2);
    Warehouse w2 = domain("B","loc2",10,3);
    Mockito.when(warehouseRepository.getAll()).thenReturn(List.of(w1, w2));

    given()
        .when().get("/warehouse")
        .then()
        .statusCode(200)
        .body("size()", is(2))
        .body("businessUnitCode", hasItems("A","B"));
  }

  @Test
  public void create_validWarehouse_returnsCreated() {
    String payload = "{\"businessUnitCode\":\"X\",\"location\":\"L\",\"capacity\":5,\"stock\":1}";
    // do nothing when operation invoked
    Mockito.doNothing().when(createWarehouseOperation).create(any(Warehouse.class));

    given()
        .contentType("application/json")
        .body(payload)
        .when().post("/warehouse")
        .then()
        .statusCode(200)
        .body("businessUnitCode", equalTo("X"))
        .body("location", equalTo("L"))
        .body("capacity", equalTo(5))
        .body("stock", equalTo(1));
  }

  @Test
  public void create_invalidWarehouse_returns400() {
    String payload = "{\"businessUnitCode\":\"X\",\"location\":\"L\",\"capacity\":5,\"stock\":1}";
    Mockito.doThrow(new IllegalArgumentException("bad")).when(createWarehouseOperation).create(any());

    given()
        .contentType("application/json")
        .body(payload)
        .when().post("/warehouse")
        .then()
        .statusCode(400)
        .body("error", containsString("bad"));
  }

  @Test
  public void getWarehouse_nonexistent_returns404WithErrorBody() {
    Mockito.when(warehouseRepository.findByBusinessUnitCode("foo")).thenReturn(null);

    given()
        .when().get("/warehouse/foo")
        .then()
        .statusCode(404)
        .body("error", containsString("not found"))
        .body("exceptionType", containsString("WebApplicationException"));
  }

  @Test
  public void getWarehouse_existing_returns200() {
    Warehouse w = domain("foo","loc",7,3);
    Mockito.when(warehouseRepository.findByBusinessUnitCode("foo")).thenReturn(w);

    given()
        .when().get("/warehouse/foo")
        .then()
        .statusCode(200)
        .body("businessUnitCode", equalTo("foo"))
        .body("location", equalTo("loc"))
        .body("capacity", equalTo(7))
        .body("stock", equalTo(3));
  }

  @Test
  public void archive_nonexistent_returns404() {
    Mockito.when(warehouseRepository.findByBusinessUnitCode("foo")).thenReturn(null);

    given()
        .when().delete("/warehouse/foo")
        .then()
        .statusCode(404);
  }

  @Test
  public void archive_invalid_returns400() {
    Warehouse w = domain("foo","loc",1,0);
    Mockito.when(warehouseRepository.findByBusinessUnitCode("foo")).thenReturn(w);
    Mockito.doThrow(new IllegalArgumentException("nop")).when(archiveWarehouseOperation).archive(w);

    given()
        .when().delete("/warehouse/foo")
        .then()
        .statusCode(400)
        .body("error", containsString("nop"));
  }

  @Test
  public void archive_existing_returns204() {
    Warehouse w = domain("foo","loc",1,0);
    Mockito.when(warehouseRepository.findByBusinessUnitCode("foo")).thenReturn(w);
    // success just do nothing

    given()
        .when().delete("/warehouse/foo")
        .then()
        .statusCode(204);
  }

  @Test
  public void replace_valid_returnsUpdated() {
    String payload = "{\"location\":\"NEW\",\"capacity\":8,\"stock\":4}";
    Warehouse updated = domain("bar","NEW",8,4);
    Mockito.doNothing().when(replaceWarehouseOperation).replace(any(Warehouse.class));
    Mockito.when(warehouseRepository.findByBusinessUnitCode("bar")).thenReturn(updated);

    given()
        .contentType("application/json")
        .body(payload)
        .when().post("/warehouse/bar/replacement")
        .then()
        .statusCode(200)
        .body("businessUnitCode", equalTo("bar"))
        .body("location", equalTo("NEW"))
        .body("capacity", equalTo(8))
        .body("stock", equalTo(4));
  }

  @Test
  public void replace_invalid_returns400() {
    String payload = "{\"location\":\"NEW\",\"capacity\":8,\"stock\":4}";
    Mockito.doThrow(new IllegalArgumentException("not ok")).when(replaceWarehouseOperation).replace(any());
    Mockito.when(warehouseRepository.findByBusinessUnitCode("bar")).thenReturn(null);

    given()
        .contentType("application/json")
        .body(payload)
        .when().post("/warehouse/bar/replacement")
        .then()
        .statusCode(400)
        .body("error", containsString("not ok"));
  }

  @Test
  public void replace_repositoryReturnsNull_causes500() {
    String payload = "{\"location\":\"NEW\",\"capacity\":8,\"stock\":4}";
    Mockito.doNothing().when(replaceWarehouseOperation).replace(any(Warehouse.class));
    Mockito.when(warehouseRepository.findByBusinessUnitCode("bar")).thenReturn(null);

    given()
        .contentType("application/json")
        .body(payload)
        .when().post("/warehouse/bar/replacement")
        .then()
        .statusCode(500);
  }
}
