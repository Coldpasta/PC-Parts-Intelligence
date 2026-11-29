package dev.pcpartsagent.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PcPartsInvestigationReport(
    UUID id, Instant createdAt, PcPartsInvestigationRequest criteria,
    List<PcPartsOffer> offers, String investigation, String skepticReview,
    String recommendation, List<String> activity, Diagnostics diagnostics
) {
    public PcPartsInvestigationReport {
        offers = offers == null ? List.of() : List.copyOf(offers);
        activity = activity == null ? List.of() : List.copyOf(activity);
    }
    public record Diagnostics(int searchQueries, int searchResults, int uniqueSourceUrls,
                              int scoutOffers, int acceptedOffers, int rejectedOffers) {}
}
