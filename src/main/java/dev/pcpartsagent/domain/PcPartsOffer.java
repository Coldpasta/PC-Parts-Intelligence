package dev.pcpartsagent.domain;

import java.math.BigDecimal;
import java.util.List;

public record PcPartsOffer(
    String category, String productName, String seller, BigDecimal pricePln,
    String availability, List<String> keySpecs, String sourceUrl, String sourceHost,
    String sourceKind, String priceEvidence, String availabilityEvidence
) {
    public PcPartsOffer {
        keySpecs = keySpecs == null ? List.of() : List.copyOf(keySpecs);
    }
}
