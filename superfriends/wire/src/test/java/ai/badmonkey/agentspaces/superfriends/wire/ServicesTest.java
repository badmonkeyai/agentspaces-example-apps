package ai.badmonkey.agentspaces.superfriends.wire;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServicesTest {

    @Test
    void everyServiceBuildsItsOwnRequest() {
        for (Services.Spec spec : Services.ALL) {
            ServiceRequest request = spec.request("INQ-1", "ACME");
            assertEquals(spec.name(), request.service());
            assertEquals(spec.requestType(), request.getClass());
            assertTrue(Services.byRequestType(spec.requestType().getName()).isPresent());
        }
        assertEquals(9, Services.gather().size());
        assertEquals(3, Services.report().size());
    }
}
