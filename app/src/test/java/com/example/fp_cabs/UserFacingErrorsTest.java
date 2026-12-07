package com.example.fp_cabs;

import com.example.fp_cabs.util.UserFacingErrors;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class UserFacingErrorsTest {
    private static final String FALLBACK = "fallback";

    @Test
    public void geminiOverloaded_mapsToAiBusy() {
        String raw = "Gemini HTTP 503: This model is currently experiencing high demand. "
                + "Spikes in demand are usually temporary. Please try again later.";
        assertEquals(UserFacingErrors.AI_BUSY, UserFacingErrors.fromRaw(raw, FALLBACK));
    }

    @Test
    public void quotaExceeded_mapsToAiBusy() {
        assertEquals(UserFacingErrors.AI_BUSY,
                UserFacingErrors.fromRaw("Gemini HTTP 429: RESOURCE_EXHAUSTED", FALLBACK));
    }

    @Test
    public void blockedProxyConnect_mapsToNoConnection() {
        // Gejala ISP yang memblokir *.workers.dev: pesannya mengandung "after 20000ms",
        // tapi tetap harus dianggap masalah koneksi, bukan timeout server.
        String raw = "failed to connect to cabs-api-proxy.fp-cabs-app.workers.dev/"
                + "[2606:4700:3037::ac43:bcf5]:443 after 20000ms";
        assertEquals(UserFacingErrors.NO_CONNECTION, UserFacingErrors.fromRaw(raw, FALLBACK));
    }

    @Test
    public void unknownHost_mapsToNoConnection() {
        assertEquals(UserFacingErrors.NO_CONNECTION,
                UserFacingErrors.fromRaw("Unable to resolve host \"example.workers.dev\"", FALLBACK));
    }

    @Test
    public void readTimeout_mapsToTimeout() {
        assertEquals(UserFacingErrors.TIMEOUT, UserFacingErrors.fromRaw("timeout", FALLBACK));
    }

    @Test
    public void unauthorized_mapsToSessionExpired() {
        assertEquals(UserFacingErrors.SESSION_EXPIRED,
                UserFacingErrors.fromRaw("Gemini HTTP 401: invalid token", FALLBACK));
    }

    @Test
    public void missingProxyUrl_mapsToServerNotReady() {
        assertEquals(UserFacingErrors.SERVER_NOT_READY, UserFacingErrors.fromRaw(
                "proxy_base_url belum dikonfigurasi di Firebase Remote Config.", FALLBACK));
    }

    @Test
    public void unknownOrEmpty_usesFallback() {
        assertEquals(FALLBACK, UserFacingErrors.fromRaw("Gemini HTTP 400: bad request", FALLBACK));
        assertEquals(FALLBACK, UserFacingErrors.fromRaw("", FALLBACK));
        assertEquals(FALLBACK, UserFacingErrors.fromRaw(null, FALLBACK));
    }

    @Test
    public void tomTomMissingKey_mapsToMapUnavailable_notAiBusy() {
        String raw = "TomTom HTTP 503: {\"error\":\"TOMTOM_API_KEY belum dikonfigurasi di Cloudflare Workers Secrets.\"}";
        assertEquals(UserFacingErrors.MAP_UNAVAILABLE, UserFacingErrors.forMapService(raw, FALLBACK));
    }

    @Test
    public void mapService_stillDetectsConnectionProblems() {
        assertEquals(UserFacingErrors.NO_CONNECTION,
                UserFacingErrors.forMapService("Unable to resolve host \"x.workers.dev\"", FALLBACK));
        assertEquals(FALLBACK, UserFacingErrors.forMapService("TomTom HTTP 400: bad query", FALLBACK));
    }
}
