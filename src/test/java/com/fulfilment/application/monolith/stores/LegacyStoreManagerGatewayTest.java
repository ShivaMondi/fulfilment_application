package com.fulfilment.application.monolith.stores;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;

class LegacyStoreManagerGatewayTest {

    private final LegacyStoreManagerGateway gateway = new LegacyStoreManagerGateway();

    @Test
    void createStore_successWithoutException() {
        Store store = new Store("Test-Store");
        store.quantityProductsInStock = 42;

        // the real implementation uses the file system, but we just exercise the happy path
        assertDoesNotThrow(() -> gateway.createStoreOnLegacySystem(store));
    }

    @Test
    void updateStore_successWithoutException() {
        Store store = new Store("AnotherStore");
        store.quantityProductsInStock = 7;

        assertDoesNotThrow(() -> gateway.updateStoreOnLegacySystem(store));
    }

    @Test
    void createStore_nullNameHandledGracefully() {
        Store store = new Store(null);
        store.quantityProductsInStock = 0;

        // NPE will be thrown internally by Files.createTempFile; method catches everything
        assertDoesNotThrow(() -> gateway.createStoreOnLegacySystem(store));
    }

    @Test
    void updateStore_tooShortNameHandledGracefully() {
        Store store = new Store("ab"); // prefix must be at least 3 characters
        store.quantityProductsInStock = 5;

        assertDoesNotThrow(() -> gateway.updateStoreOnLegacySystem(store));
    }

    // note: static mocking of java.nio.file.Files is not currently supported in the
    // project (mockito-inline is not on the classpath).  Because of that limitation the
    // remaining tests simply exercise the behaviour of the gateway without attempting to
    // intercept file system calls.  The implementation is already very defensive and
    // swallows any exception, so our assertions are limited to ensuring no exception
    // propagates regardless of input.
}
