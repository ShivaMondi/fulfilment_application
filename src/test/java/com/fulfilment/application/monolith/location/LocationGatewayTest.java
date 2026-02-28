package com.fulfilment.application.monolith.location;

import static org.junit.jupiter.api.Assertions.*;

import com.fulfilment.application.monolith.location.LocationGateway;
import com.fulfilment.application.monolith.warehouses.domain.models.Location;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

public class LocationGatewayTest {

  private final LocationGateway locationGateway = new LocationGateway();

  /**
   * Validate that every hard‑coded identifier resolves with the correct
   * attributes. The list below mirrors the static initialiser in
   * {@link LocationGateway} so that the test will fail if someone modifies
   * the source but forgets to update the tests.
   */
  @ParameterizedTest
  @MethodSource("existingLocations")
  public void testResolveExistingLocations(String identifier,
                                           int maxWarehouses,
                                           int maxCapacity) {
    Location location = locationGateway.resolveByIdentifier(identifier);
    assertNotNull(location, "Expected non-null location for " + identifier);
    assertEquals(identifier, location.identifier());
    assertEquals(maxWarehouses, location.maxNumberOfWarehouses());
    assertEquals(maxCapacity, location.maxCapacity());
  }

  private static Stream<Arguments> existingLocations() {
    return Stream.of(
        Arguments.of("ZWOLLE-001", 1, 40),
        Arguments.of("ZWOLLE-002", 2, 50),
        Arguments.of("AMSTERDAM-001", 5, 100),
        Arguments.of("AMSTERDAM-002", 3, 75),
        Arguments.of("TILBURG-001", 1, 40),
        Arguments.of("HELMOND-001", 1, 45),
        Arguments.of("EINDHOVEN-001", 2, 70),
        Arguments.of("VETSBY-001", 1, 90)
    );
  }

  /**
   * A few values that should *not* resolve to a location.  The case-
   * sensitivity check is deliberate: identifiers are exact matches.
   */
  @ParameterizedTest
  @MethodSource("nonExistingIdentifiers")
  public void testResolveNonExistingLocationShouldReturnNull(String id) {
    Location location = locationGateway.resolveByIdentifier(id);
    assertNull(location, "Expected null for identifier <" + id + ">");
  }

  private static Stream<String> nonExistingIdentifiers() {
    return Stream.of(null, "UNKNOWN", "", "zwolle-001");
  }

  /**
   * Kept for historical reasons; a simple sanity check that the gateway
   * still returns a real object for the first identifier.
   */
  @Test
  public void smokeTestFirstEntry() {
    Location location = locationGateway.resolveByIdentifier("ZWOLLE-001");
    assertNotNull(location);
  }
}
