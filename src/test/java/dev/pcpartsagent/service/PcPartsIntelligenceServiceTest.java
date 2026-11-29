package dev.pcpartsagent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.pcpartsagent.agent.AgentGateway;
import dev.pcpartsagent.agent.TavilySearchGateway;
import dev.pcpartsagent.domain.PcPartsInvestigationRequest;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PcPartsIntelligenceServiceTest {
    @Test
    void acceptsOfferOnlyWhenPriceIsPresentInExactTavilySource() {
        AgentGateway agents = mock(AgentGateway.class);
        TavilySearchGateway tavily = mock(TavilySearchGateway.class);
        when(tavily.search(anyString(), anyInt())).thenReturn("""
            {"results":[{"title":"RTX product","url":"https://shop.example.com/rtx","content":"RTX 5070 12GB. Seller Shop. Cena 2 499 zł. Produkt dostępny w magazynie."}]}
            """);
        when(agents.run(eq("SCOUT"), anyString(), anyString())).thenReturn("""
            [{"category":"GPU","productName":"RTX 5070 12GB","seller":"Shop","pricePln":2499,
              "availability":"IN_STOCK","keySpecs":["12GB"],"sourceUrl":"https://shop.example.com/rtx",
              "priceEvidence":"2 499 zł","availabilityEvidence":"Produkt dostępny w magazynie"}]
            """);
        when(agents.run(eq("INVESTIGATOR"), anyString(), anyString())).thenReturn("Comparison");
        when(agents.run(eq("SKEPTIC"), anyString(), anyString())).thenReturn("Caveats");
        when(agents.run(eq("DECISION"), anyString(), anyString())).thenReturn("Shortlist");

        var service = new PcPartsIntelligenceService(agents, tavily, new ObjectMapper());
        var report = service.investigate(new PcPartsInvestigationRequest(
            new BigDecimal("6000"), "gaming", "1440p", "value"));

        assertEquals(1, report.offers().size());
        assertEquals(new BigDecimal("2499"), report.offers().getFirst().pricePln());
        assertEquals("IN_STOCK", report.offers().getFirst().availability());
        assertEquals(4, report.diagnostics().searchQueries());
        verify(agents).run(eq("DECISION"), anyString(), anyString());
    }

    @Test
    void rejectsPriceThatDoesNotMatchSourceEvidence() {
        AgentGateway agents = mock(AgentGateway.class);
        TavilySearchGateway tavily = mock(TavilySearchGateway.class);
        when(tavily.search(anyString(), anyInt())).thenReturn("""
            {"results":[{"title":"GPU","url":"https://shop.example.com/gpu","content":"RTX 5070 price 2 499 zł"}]}
            """);
        when(agents.run(eq("SCOUT"), anyString(), anyString())).thenReturn("""
            [{"category":"GPU","productName":"RTX 5070","seller":"Shop","pricePln":1999,
              "availability":"UNKNOWN","keySpecs":[],"sourceUrl":"https://shop.example.com/gpu",
              "priceEvidence":"2 499 zł","availabilityEvidence":""}]
            """);

        var service = new PcPartsIntelligenceService(agents, tavily, new ObjectMapper());
        var report = service.investigate(new PcPartsInvestigationRequest(
            new BigDecimal("5000"), "gaming", "1080p", ""));
        assertTrue(report.offers().isEmpty());
        assertEquals(0, report.diagnostics().acceptedOffers());
        verify(agents, never()).run(eq("INVESTIGATOR"), anyString(), anyString());
    }

    @Test
    void rejectsOfferFromUrlNotReturnedByTavily() {
        AgentGateway agents = mock(AgentGateway.class);
        TavilySearchGateway tavily = mock(TavilySearchGateway.class);
        when(tavily.search(anyString(), anyInt())).thenReturn("""
            {"results":[{"title":"GPU","url":"https://shop.example.com/real","content":"RTX price 2 499 zł"}]}
            """);
        when(agents.run(eq("SCOUT"), anyString(), anyString())).thenReturn("""
            [{"category":"GPU","productName":"RTX","seller":"Shop","pricePln":2499,
              "availability":"UNKNOWN","keySpecs":[],"sourceUrl":"https://other.example.com/item",
              "priceEvidence":"2 499 zł","availabilityEvidence":""}]
            """);

        var service = new PcPartsIntelligenceService(agents, tavily, new ObjectMapper());
        var report = service.investigate(new PcPartsInvestigationRequest(
            new BigDecimal("5000"), "gaming", "1080p", ""));
        assertTrue(report.offers().isEmpty());
        assertEquals(0, report.diagnostics().acceptedOffers());
    }


    @Test
    void rejectsCeneoCategoryPageEvenWhenPriceMatches() {
        AgentGateway agents = mock(AgentGateway.class);
        TavilySearchGateway tavily = mock(TavilySearchGateway.class);
        when(tavily.search(anyString(), anyInt())).thenAnswer(invocation ->
            invocation.<String>getArgument(0).contains("pamięć RAM") ? """
                {"results":[{"title":"Pamięci RAM DDR5 32GB 6000MHz","url":"https://www.ceneo.pl/Pamieci_RAM/Czestotliwosc:6000MHz/Pojemnosc:32GB/Typ_pamieci:DDR5.htm","content":"Team Group Vulcan DDR5 32GB 6000MHz CL38. Seller Ceneo. Cena 3 040,14 zł."}]}
                """ : "{\"results\":[]}");

        when(agents.run(eq("SCOUT"), anyString(), anyString())).thenReturn("""
            [{"category":"RAM","productName":"Team Group Vulcan DDR5 32GB 6000MHz CL38","seller":"Ceneo",
              "pricePln":3040.14,"availability":"UNKNOWN","keySpecs":[],"sourceUrl":"https://www.ceneo.pl/Pamieci_RAM/Czestotliwosc:6000MHz/Pojemnosc:32GB/Typ_pamieci:DDR5.htm",
              "priceEvidence":"3 040,14 zł","availabilityEvidence":""}]
            """);
        var service = new PcPartsIntelligenceService(agents, tavily, new ObjectMapper());
        var report = service.investigate(new PcPartsInvestigationRequest(
            new BigDecimal("6000"), "gaming", "1440p", "value"));
        assertTrue(report.offers().isEmpty());
        assertEquals(0, report.diagnostics().acceptedOffers());
    }

    @Test
    void rejectsOfferWhenSourceCategoryDoesNotMatch() {
        AgentGateway agents = mock(AgentGateway.class);
        TavilySearchGateway tavily = mock(TavilySearchGateway.class);
        when(tavily.search(anyString(), anyInt())).thenAnswer(invocation ->
            invocation.<String>getArgument(0).contains("dysk SSD") ? """
                {"results":[{"title":"Kingston NV3 2TB","url":"https://shop.example.com/nv3","content":"Kingston NV3 2TB Seller Shop 1 279 zł"}]}
                """ : "{\"results\":[]}");

        when(agents.run(eq("SCOUT"), anyString(), anyString())).thenReturn("""
            [{"category":"GPU","productName":"Kingston NV3 2TB","seller":"Shop","pricePln":1279,
              "availability":"UNKNOWN","keySpecs":[],"sourceUrl":"https://shop.example.com/nv3",
              "priceEvidence":"1 279 zł","availabilityEvidence":""}]
            """);
        var service = new PcPartsIntelligenceService(agents, tavily, new ObjectMapper());
        var report = service.investigate(new PcPartsInvestigationRequest(
            new BigDecimal("6000"), "gaming", "1440p", "value"));
        assertTrue(report.offers().isEmpty());
    }

    @Test
    void rejectsProductNameNotPresentInSource() {
        AgentGateway agents = mock(AgentGateway.class);
        TavilySearchGateway tavily = mock(TavilySearchGateway.class);
        when(tavily.search(anyString(), anyInt())).thenReturn("""
            {"results":[{"title":"RTX 5070","url":"https://shop.example.com/rtx","content":"RTX 5070 Seller Shop 2 499 zł"}]}
            """);
        when(agents.run(eq("SCOUT"), anyString(), anyString())).thenReturn("""
            [{"category":"GPU","productName":"RTX 5080","seller":"Shop","pricePln":2499,
              "availability":"UNKNOWN","keySpecs":[],"sourceUrl":"https://shop.example.com/rtx",
              "priceEvidence":"2 499 zł","availabilityEvidence":""}]
            """);
        var service = new PcPartsIntelligenceService(agents, tavily, new ObjectMapper());
        var report = service.investigate(new PcPartsInvestigationRequest(
            new BigDecimal("6000"), "gaming", "1440p", "value"));
        assertTrue(report.offers().isEmpty());
    }

    @Test
    void doesNotTreatGenericAvailabilityWordingAsInStock() {
        AgentGateway agents = mock(AgentGateway.class);
        TavilySearchGateway tavily = mock(TavilySearchGateway.class);
        when(tavily.search(anyString(), anyInt())).thenReturn("""
            {"results":[{"title":"RTX 5070","url":"https://shop.example.com/rtx","content":"RTX 5070 Seller Shop 2 499 zł. Sprawdź dostępność."}]}
            """);
        when(agents.run(eq("SCOUT"), anyString(), anyString())).thenReturn("""
            [{"category":"GPU","productName":"RTX 5070","seller":"Shop","pricePln":2499,
              "availability":"IN_STOCK","keySpecs":[],"sourceUrl":"https://shop.example.com/rtx",
              "priceEvidence":"2 499 zł","availabilityEvidence":"Sprawdź dostępność"}]
            """);
        when(agents.run(eq("INVESTIGATOR"), anyString(), anyString())).thenReturn("Analysis");
        when(agents.run(eq("SKEPTIC"), anyString(), anyString())).thenReturn("Caveats");
        when(agents.run(eq("DECISION"), anyString(), anyString())).thenReturn("Decision");
        var service = new PcPartsIntelligenceService(agents, tavily, new ObjectMapper());
        var report = service.investigate(new PcPartsInvestigationRequest(
            new BigDecimal("6000"), "gaming", "1440p", "value"));
        assertEquals("UNKNOWN", report.offers().getFirst().availability());
    }

}
