package edu.hitsz.aircraftwar2026.network;

import org.junit.Test;
import static org.junit.Assert.*;

public class CloudEndpointTest {
    @Test public void originIsNormalizedAndPathsAreBuiltCentrally() {
        CloudEndpoint endpoint = CloudEndpoint.parse(" HTTP://LOCALHOST:8080/ ");
        assertEquals("http://localhost:8080", endpoint.origin);
        assertEquals("http://localhost:8080/api/ranks", endpoint.uploadUrl());
        assertEquals("http://localhost:8080/api/ranks?difficulty=hard", endpoint.listUrl("hard"));
    }
    @Test public void httpsAndIpv6OriginsAreSupported() {
        assertEquals("https://example.com/api/ranks", CloudEndpoint.parse("https://example.com").uploadUrl());
        assertEquals("http://[::1]:8080/api/ranks", CloudEndpoint.parse("http://[::1]:8080").uploadUrl());
    }
    @Test public void credentialsQueryFragmentsAndPathsAreRejected() {
        for (String value : new String[]{"http://a:secret@localhost:8080", "http://localhost/api/ranks",
                "http://localhost?q=1", "http://localhost#fragment"}) {
            invalid(() -> CloudEndpoint.parse(value));
        }
    }
    @Test public void unsupportedSchemesHostsAndPortsAreRejected() {
        for (String value : new String[]{"", "10.0.2.2:8080", "ftp://localhost", "http://",
                "http://localhost:0", "http://localhost:65536", "http://a b:8080"}) {
            invalid(() -> CloudEndpoint.parse(value));
        }
    }
    @Test public void difficultyCannotInjectQueryParameters() {
        invalid(() -> CloudEndpoint.parse("http://localhost").listUrl("normal&x=1"));
    }
    private void invalid(Runnable action) {
        try { action.run(); fail("Expected invalid address"); }
        catch (IllegalArgumentException expected) { }
    }
}
