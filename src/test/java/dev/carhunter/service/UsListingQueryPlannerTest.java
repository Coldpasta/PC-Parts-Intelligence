package dev.carhunter.service;

import dev.carhunter.domain.SearchRequest;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UsListingQueryPlannerTest {
    private final UsListingQueryPlanner planner = new UsListingQueryPlanner();

    private SearchRequest criteria() {
        return new SearchRequest("US", "PL", new BigDecimal("25000"), "USD",
                "Toyota", "RAV4", "SUV", List.of("hybrid"), "automatic",
                2021, 2025, 90000, List.of("dealer", "private"), "CA", null, 5);
    }

    @Test
    void producesThreeComplementaryQueriesPerApprovedMarketplace() {
        List<String> queries = planner.plan(criteria());
        assertEquals(12, queries.size());
        assertEquals(4, queries.stream().filter(q -> q.contains("site:cars.com")).count());
        assertEquals(4, queries.stream().filter(q -> q.contains("site:autotrader.com")).count());
        assertEquals(4, queries.stream().filter(q -> q.contains("site:cargurus.com")).count());
    }

    @Test
    void doesNotRequireTitleEvidenceInDiscoveryQueries() {
        assertTrue(planner.plan(criteria()).stream().noneMatch(q -> q.toLowerCase().contains("clean title")));
    }

    @Test
    void retainsImportantBuyerConstraintsAcrossAtLeastOneQueryVariant() {
        List<String> queries = planner.plan(criteria());
        assertTrue(queries.stream().anyMatch(q -> q.contains("25000")));
        assertTrue(queries.stream().anyMatch(q -> q.contains("CA")));
        assertTrue(queries.stream().anyMatch(q -> q.contains("hybrid")));
        assertTrue(queries.stream().anyMatch(q -> q.contains("automatic")));
        assertTrue(queries.stream().anyMatch(q -> q.contains("2021 2025")));
        assertTrue(queries.stream().anyMatch(q -> q.contains("\"toyota rav4 hybrid\"")));
        assertTrue(queries.stream().anyMatch(q -> q.contains("vin mileage price")));
    }

    @Test
    void fallsBackToGeneralUsedCarWhenMakeAndModelAreMissing() {
        SearchRequest broad = new SearchRequest("US", "PL", new BigDecimal("15000"), "USD",
                null, null, null, List.of(), null, null, null, null, List.of(), null, null, 3);
        assertTrue(planner.plan(broad).stream().allMatch(q -> q.contains("used car")));
    }
}
