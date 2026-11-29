package dev.carhunter.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ListingPageVerifierTest {
    private final ListingPageVerifier verifier = new ListingPageVerifier();

    @Test
    void verifiesTitleQuoteAgainstPreviouslyFetchedVisibleText() {
        ListingPageVerifier.PageInspection page = new ListingPageVerifier.PageInspection(
                true, "2022 Toyota RAV4 Hybrid. Clean Title. 50000 miles.",
                "Visible page text extracted.", java.time.Instant.parse("2026-11-24T00:00:00Z"));
        ListingPageVerifier.Verification result = verifier.verify(page, "Clean Title");
        assertTrue(result.verified());
        assertTrue(result.reason().contains("visible text"));
    }

    @Test
    void rejectsTitleQuoteMissingFromPreviouslyFetchedVisibleText() {
        ListingPageVerifier.PageInspection page = new ListingPageVerifier.PageInspection(
                true, "2022 Toyota RAV4 Hybrid. Title status not provided.",
                "Visible page text extracted.", java.time.Instant.now());
        ListingPageVerifier.Verification result = verifier.verify(page, "Clean Title");
        assertFalse(result.verified());
    }

    @Test
    void refusesHostsOutsideMarketplaceAllowlistWithoutMakingRequest() {
        ListingPageVerifier.Verification result =
                verifier.verify("https://example.com/vehicle/123", "Clean title");
        assertFalse(result.verified());
        assertTrue(result.reason().contains("approved HTTPS marketplace hosts"));
        assertNotNull(result.retrievedAt());
    }

    @Test
    void refusesUnapprovedHostsDuringPageInspectionWithoutMakingRequest() {
        ListingPageVerifier.PageInspection result = verifier.inspect("https://example.com/vehicle/123");
        assertFalse(result.fetched());
        assertTrue(result.reason().contains("approved HTTPS marketplace hosts"));
        assertTrue(result.visibleText().isBlank());
    }

    @Test
    void refusesNonHttpsListingUrls() {
        ListingPageVerifier.Verification result =
                verifier.verify("http://cars.com/vehicledetail/123", "Clean title");
        assertFalse(result.verified());
        assertTrue(result.reason().contains("approved HTTPS marketplace hosts"));
    }

    @Test
    void refusesUriUserInfo() {
        ListingPageVerifier.Verification result =
                verifier.verify("https://user@cars.com/vehicledetail/123", "Clean title");
        assertFalse(result.verified());
        assertTrue(result.reason().contains("approved HTTPS marketplace hosts"));
    }

    @Test
    void refusesNonStandardPorts() {
        ListingPageVerifier.Verification result =
                verifier.verify("https://cars.com:8443/vehicledetail/123", "Clean title");
        assertFalse(result.verified());
        assertTrue(result.reason().contains("approved HTTPS marketplace hosts"));
    }
}
