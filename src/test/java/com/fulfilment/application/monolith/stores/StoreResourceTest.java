package com.fulfilment.application.monolith.stores;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import org.mockito.Mockito;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.mockito.InjectMock;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Unit-style tests exercising the HTTP endpoints exposed by {@link StoreResource}.
 * <p>
 * Most of the behaviour is exercised via REST calls so that the JAX‑RS
 * filters/providers (especially the {@link StoreResource.ErrorMapper}) are
 * exercised as well.  We mock the legacy gateway so that event delivery can be
 * verified without talking to the external system.
 */
@QuarkusTest
public class StoreResourceTest {

  @InjectMock
  LegacyStoreManagerGateway legacyGateway;

  @BeforeEach
  @Transactional
  public void cleanup() {
    Store.deleteAll();
  }

  @Test
  public void getAll_whenNoStores_returnsEmptyJsonArray() {
    given()
        .when().get("/store")
        .then()
        .statusCode(200)
        .body("size()", is(0));
  }

  @Test
  public void getSingle_nonexistentStore_returns404WithErrorBody() {
    given()
        .when().get("/store/12345")
        .then()
        .statusCode(404)
        .body("error", containsString("does not exist"))
        .body("exceptionType", containsString("WebApplicationException"));
  }

  @Test
  public void create_withIdSet_returns422() {
    String payload = "{\"id\":123,\"name\":\"foo\",\"quantityProductsInStock\":10}";
    given()
        .contentType("application/json")
        .body(payload)
        .when().post("/store")
        .then()
        .statusCode(422)
        .body("error", containsString("Id was invalidly set"));
  }

  @Test
  public void create_validStore_persistsAndFiresEvent() throws InterruptedException {
    Mockito.reset(legacyGateway);

    String payload = "{\"name\":\"MyStore\",\"quantityProductsInStock\":5}";
    given()
        .contentType("application/json")
        .body(payload)
        .when().post("/store")
        .then()
        .statusCode(201)
        .body("id", notNullValue())
        .body("name", equalTo("MyStore"))
        .body("quantityProductsInStock", equalTo(5));

    // asynchronous event handling
    Thread.sleep(200);
    verify(legacyGateway, times(1)).createStoreOnLegacySystem(any(Store.class));
  }

  @Test
  public void put_missingName_returns422() {
    String payload = "{\"quantityProductsInStock\":10}";
    given()
        .contentType("application/json")
        .body(payload)
        .when().put("/store/1")
        .then()
        .statusCode(422)
        .body("error", containsString("Store Name was not set"));
  }

  @Test
  public void put_nonexistentStore_returns404() {
    String payload = "{\"name\":\"foo\",\"quantityProductsInStock\":7}";
    given()
        .contentType("application/json")
        .body(payload)
        .when().put("/store/999")
        .then()
        .statusCode(404);
  }

  @Test
  public void put_existingStore_updatesAndFiresEvent() throws InterruptedException {
    // create first
    Store store = persistNewStore("original", 1);

    Mockito.reset(legacyGateway);
    String payload = "{\"name\":\"updated\",\"quantityProductsInStock\":42}";
    given()
        .contentType("application/json")
        .body(payload)
        .when().put("/store/" + store.id)
        .then()
        .statusCode(200)
        .body("name", equalTo("updated"))
        .body("quantityProductsInStock", equalTo(42));

    Thread.sleep(200);
    verify(legacyGateway, times(1)).updateStoreOnLegacySystem(any(Store.class));
  }

  @Test
  public void patch_existingStore_partialUpdate() throws InterruptedException {
    Store store = persistNewStore("foo", 5);

    Mockito.reset(legacyGateway);
    String payload = "{\"name\":\"bar\"}";
    given()
        .contentType("application/json")
        .body(payload)
        .when().patch("/store/" + store.id)
        .then()
        .statusCode(200)
        .body("name", equalTo("bar"))
        .body("quantityProductsInStock", equalTo(5));

    Thread.sleep(200);
    verify(legacyGateway, times(1)).updateStoreOnLegacySystem(any(Store.class));
  }

  @Test
  public void patch_existingStore_updateBothFields() throws InterruptedException {
    Store store = persistNewStore("foo", 5);

    Mockito.reset(legacyGateway);
    String payload = "{\"name\":\"bar\",\"quantityProductsInStock\":9}";
    given()
        .contentType("application/json")
        .body(payload)
        .when().patch("/store/" + store.id)
        .then()
        .statusCode(200)
        .body("name", equalTo("bar"))
        .body("quantityProductsInStock", equalTo(9));

    Thread.sleep(200);
    verify(legacyGateway, times(1)).updateStoreOnLegacySystem(any(Store.class));
  }

  @Test
  public void patch_missingName_returns422() {
    String payload = "{\"quantityProductsInStock\":10}";
    given()
        .contentType("application/json")
        .body(payload)
        .when().patch("/store/1")
        .then()
        .statusCode(422)
        .body("error", containsString("Store Name was not set"));
  }


  @Transactional
  Store persistNewStore(String name, int qty) {
    Store store = new Store();
    store.name = name;
    store.quantityProductsInStock = qty;
    store.persist();
    return store;
  }

  @Test
  public void delete_nonexistentStore_returns404() {
    given()
        .when().delete("/store/12345")
        .then()
        .statusCode(404);
  }

  @Test
  public void delete_existingStore_returns204() {
    Store store = persistNewStore("toDelete", 2);

    given()
        .when().delete("/store/" + store.id)
        .then()
        .statusCode(204);

    // verify gone
    given().when().get("/store/" + store.id).then().statusCode(404);
  }
}
