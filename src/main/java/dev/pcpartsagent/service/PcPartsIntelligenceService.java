package dev.pcpartsagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.pcpartsagent.agent.AgentGateway;
import dev.pcpartsagent.agent.TavilySearchGateway;
import dev.pcpartsagent.domain.*;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PcPartsIntelligenceService {
    private static final List<String> CATEGORIES = List.of("GPU", "CPU", "RAM", "SSD");
    private static final Pattern PRICE = Pattern.compile("(?i)([0-9][0-9\\s\\u00a0.,]*)\\s*(?:zł|zl|PLN)");
    private final AgentGateway agents;
    private final TavilySearchGateway tavily;
    private final ObjectMapper mapper;

    public PcPartsIntelligenceService(AgentGateway agents, TavilySearchGateway tavily, ObjectMapper mapper) {
        this.agents = agents;
        this.tavily = tavily;
        this.mapper = mapper;
    }

    public PcPartsInvestigationReport investigate(PcPartsInvestigationRequest request) {
        List<String> activity = new ArrayList<>();
        List<String> queries = List.of(
            "karta graficzna GPU " + request.useCase() + " " + request.targetResolution() + " cena PLN sklep",
            "procesor CPU " + request.useCase() + " cena PLN sklep",
            "pamięć RAM DDR5 32GB cena PLN sklep",
            "dysk SSD NVMe 2TB cena PLN sklep"
        );
        List<SearchSource> found = new ArrayList<>();
        for (int i = 0; i < queries.size(); i++) {
            String raw = tavily.search(queries.get(i), 8);
            found.addAll(parseResults(raw, CATEGORIES.get(i)));
            activity.add("TAVILY: completed " + CATEGORIES.get(i) + " component search.");
        }
        Map<String, SearchSource> unique = new LinkedHashMap<>();
        found.forEach(s -> unique.putIfAbsent(s.url(), s));
        List<SearchSource> sources = new ArrayList<>(unique.values());
        activity.add("DISCOVERY: " + found.size() + " results, " + sources.size() + " unique source URLs.");

        if (sources.isEmpty()) {
            return report(request, List.of(), "", "", "No usable sources were returned; no recommendation generated.",
                activity, new PcPartsInvestigationReport.Diagnostics(4, found.size(), 0, 0, 0, 0));
        }

        String scout = agents.run("SCOUT",
            "Extract individual PC component offers from the supplied search evidence. Return ONLY JSON array. " +
            "Each item: category (GPU/CPU/RAM/SSD), productName, seller, pricePln (number), availability " +
            "(IN_STOCK/LOW_STOCK/OUT_OF_STOCK/UNKNOWN), keySpecs (array), sourceUrl (exact URL), " +
            "priceEvidence (exact price text copied from content), availabilityEvidence (exact supporting phrase or empty). " +
            "Do not invent values. Only extract offers whose price is explicitly present in the source content.",
            toJson(request, sources));
        List<ScoutOffer> extracted = parseScout(scout);
        List<PcPartsOffer> accepted = new ArrayList<>();
        int rejected = 0;
        for (ScoutOffer offer : extracted) {
            PcPartsOffer valid = validate(offer, sources);
            if (valid == null) rejected++; else accepted.add(valid);
        }
        accepted = dedupe(accepted);
        activity.add("SCOUT: extracted " + extracted.size() + "; evidence checks accepted " + accepted.size()
            + " and rejected " + rejected + ".");
        if (accepted.isEmpty()) {
            return report(request, List.of(), "", "",
                "No offer passed deterministic source and price verification. No purchase recommendation generated.",
                activity, new PcPartsInvestigationReport.Diagnostics(4, found.size(), sources.size(),
                    extracted.size(), 0, rejected));
        }

        String verified = toJson(accepted);
        String context = "USER CRITERIA:\n" + toJson(request) + "\nVERIFIED OFFERS:\n" + verified;
        String analysis = agents.run("INVESTIGATOR",
            "Compare only the verified offers for the user's use case and budget. Explain performance tier, value " +
            "and trade-offs. Do not invent benchmarks or compatibility. Explicitly flag motherboard/socket, PSU, " +
            "case clearance, cooling and BIOS checks. Separate facts from inference. Cite exact offer URLs.", context);
        activity.add("INVESTIGATOR: assessed verified offers against the requested build goal.");

        String skeptic = agents.run("SKEPTIC",
            "Challenge the investigator. Check for stale articles, category pages, implausible prices, weak stock " +
            "evidence, model mismatches, unsupported benchmarks and missing compatibility. Do not invent facts. " +
            "Identify URLs and unknowns.", context + "\nINVESTIGATION:\n" + analysis);
        activity.add("SKEPTIC: challenged source quality, prices, availability and assumptions.");

        String decision = agents.run("DECISION",
            "Give a concise evidence-qualified buying recommendation and shortlist. Respect total budget and priorities. " +
            "Do not claim a compatible complete PC build: only GPU, CPU, RAM and SSD were researched. Distinguish " +
            "verified listing facts from advice. Highlight weak/stale sources and what must be checked before purchase. " +
            "If evidence is insufficient, say so.", context + "\nINVESTIGATION:\n" + analysis + "\nSKEPTIC:\n" + skeptic);
        activity.add("DECISION: produced a qualified shortlist and trade-off summary.");
        return report(request, accepted, analysis, skeptic, decision, activity,
            new PcPartsInvestigationReport.Diagnostics(4, found.size(), sources.size(),
                extracted.size(), accepted.size(), rejected));
    }

    private List<SearchSource> parseResults(String raw, String category) {
        List<SearchSource> result = new ArrayList<>();
        try {
            JsonNode root = mapper.readTree(raw);
            JsonNode rows = root.path("results");
            if (!rows.isArray()) return result;
            for (JsonNode row : rows) {
                String url = row.path("url").asText("");
                String content = row.path("content").asText("");
                String title = row.path("title").asText("");
                if (isPublicHttps(url) && !content.isBlank()) {
                    result.add(new SearchSource(category, title, url, content.substring(0, Math.min(content.length(), 5000))));
                }
            }
        } catch (Exception ignored) { }
        return result;
    }

    private List<ScoutOffer> parseScout(String raw) {
        try {
            String json = raw == null ? "" : raw.trim();
            int start = json.indexOf('['), end = json.lastIndexOf(']');
            if (start < 0 || end < start) return List.of();
            JsonNode array = mapper.readTree(json.substring(start, end + 1));
            List<ScoutOffer> result = new ArrayList<>();
            for (JsonNode n : array) {
                List<String> specs = new ArrayList<>();
                n.path("keySpecs").forEach(v -> specs.add(v.asText()));
                result.add(new ScoutOffer(
                    n.path("category").asText(""), n.path("productName").asText(""),
                    n.path("seller").asText(""), n.path("pricePln").decimalValue(),
                    n.path("availability").asText("UNKNOWN"), specs, n.path("sourceUrl").asText(""),
                    n.path("priceEvidence").asText(""), n.path("availabilityEvidence").asText("")
                ));
            }
            return result;
        } catch (Exception e) { return List.of(); }
    }

    private PcPartsOffer validate(ScoutOffer o, List<SearchSource> sources) {
        if (!CATEGORIES.contains(o.category()) || o.productName().isBlank() ||
            o.pricePln() == null || o.pricePln().signum() <= 0 ||
            o.pricePln().compareTo(new BigDecimal("100000")) > 0 || !isPublicHttps(o.sourceUrl())) return null;
        SearchSource source = sources.stream().filter(s -> s.url().equals(o.sourceUrl())).findFirst().orElse(null);
        if (source == null || !source.category().equals(o.category()) ||
            isLikelyListing(source) || o.seller().isBlank() || o.priceEvidence().isBlank()) return null;

        String searchableText = normalizeProductText(source.title() + " " + source.content());
        String normalizedProduct = normalizeProductText(o.productName());
        if (normalizedProduct.isBlank() || !searchableText.contains(normalizedProduct)) return null;
        if (!searchableText.contains(normalizeProductText(o.seller()))) return null;
        if (!normalize(source.content()).contains(normalize(o.priceEvidence()))) return null;

        Matcher matcher = PRICE.matcher(o.priceEvidence());
        if (!matcher.find()) return null;
        BigDecimal quoted = parsePrice(matcher.group(1));
        if (quoted == null || quoted.compareTo(o.pricePln()) != 0) return null;

        String availability = "UNKNOWN";
        String availabilityEvidence = "";
        if (o.availabilityEvidence() != null && !o.availabilityEvidence().isBlank() &&
            normalize(source.content()).contains(normalize(o.availabilityEvidence()))) {
            String phrase = normalize(o.availabilityEvidence());
            if (phrase.matches(".*(brak w magazynie|niedostępny|niedostepny|wyprzedany|out of stock|sold out).*")) availability = "OUT_OF_STOCK";
            else if (phrase.matches(".*(ostatnie sztuki|mała ilość|mala ilosc|low stock|limited stock).*")) availability = "LOW_STOCK";
            else if (phrase.matches(".*(dostępny w magazynie|dostepny w magazynie|w magazynie|in stock|available now).*")) availability = "IN_STOCK";
            if (!availability.equals("UNKNOWN")) availabilityEvidence = o.availabilityEvidence();
        }
        String host = URI.create(o.sourceUrl()).getHost();
        String kind = "PRODUCT_DETAIL_PAGE";
        return new PcPartsOffer(o.category(), o.productName(), o.seller(), o.pricePln(), availability,
            o.keySpecs(), o.sourceUrl(), host, kind, o.priceEvidence(), availabilityEvidence);
    }

    private boolean isLikelyListing(SearchSource source) {
        String title = normalizeProductText(source.title());
        String url = source.url().toLowerCase(Locale.ROOT);
        String path = URI.create(source.url()).getPath();
        String normalizedPath = path == null ? "" : path.toLowerCase(Locale.ROOT);
        if (title.matches(".*\\b(wyniki wyszukiwania|lista produktow|kategoria produktow|product listing|search results|category).*")) {
            return true;
        }
        if (normalizedPath.matches(".*(/search|/category|/categories|/listing|/listings)(/.*)?$")) {
            return true;
        }
        // Ceneo category/filter pages encode facets in the path (e.g. Brand:value).
        if (URI.create(source.url()).getHost().toLowerCase(Locale.ROOT).endsWith("ceneo.pl") &&
            normalizedPath.contains(":") && normalizedPath.endsWith(".htm")) {
            return true;
        }
        return url.matches(".*[?&](q|query|search|category)=.*");
    }

    private String normalizeProductText(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N}]+", " ").replaceAll("\\s+", " ").trim();
    }

    private boolean isPublicHttps(String value) {
        try {
            URI u = URI.create(value);
            String host = u.getHost();
            return "https".equalsIgnoreCase(u.getScheme()) && host != null && host.contains(".") &&
                u.getUserInfo() == null && (u.getPort() == -1 || u.getPort() == 443) &&
                !host.equalsIgnoreCase("localhost") && !host.endsWith(".local") &&
                !host.matches("[0-9.]+");
        } catch (Exception e) { return false; }
    }

    private BigDecimal parsePrice(String text) {
        try {
            String n = text.replace("\u00a0", "").replaceAll("\\s", "").replace(",", ".");
            if (n.matches("\\d{1,3}(?:\\.\\d{3})+")) n = n.replace(".", "");
            return new BigDecimal(n);
        } catch (Exception e) { return null; }
    }
    private String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replace("\u00a0", " ")
            .replaceAll("\\s+", " ").trim();
    }
    private List<PcPartsOffer> dedupe(List<PcPartsOffer> offers) {
        Map<String, PcPartsOffer> map = new LinkedHashMap<>();
        for (PcPartsOffer o : offers) map.putIfAbsent(o.category() + "|" + o.sourceUrl(), o);
        return new ArrayList<>(map.values());
    }
    private String toJson(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Could not serialize research context", e); }
    }
    private String toJson(PcPartsInvestigationRequest request, List<SearchSource> sources) {
        return "CRITERIA:\n" + toJson(request) + "\nSOURCES:\n" + toJson(sources);
    }
    private PcPartsInvestigationReport report(PcPartsInvestigationRequest request, List<PcPartsOffer> offers,
        String analysis, String skeptic, String decision, List<String> activity,
        PcPartsInvestigationReport.Diagnostics diagnostics) {
        return new PcPartsInvestigationReport(UUID.randomUUID(), Instant.now(), request, offers,
            analysis, skeptic, decision, activity, diagnostics);
    }

    private record SearchSource(String category, String title, String url, String content) {}
    private record ScoutOffer(String category, String productName, String seller, BigDecimal pricePln,
        String availability, List<String> keySpecs, String sourceUrl, String priceEvidence,
        String availabilityEvidence) {}
}
