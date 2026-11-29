package dev.carhunter.service;

import dev.carhunter.domain.SearchRequest;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds a small set of complementary, bounded searches. Discovery queries deliberately
 * avoid evidence requirements (such as Clean Title); evidence is checked after discovery.
 */
@Component
public class UsListingQueryPlanner {
    private static final List<String> MARKETPLACES = List.of(
            "site:cars.com",
            "site:autotrader.com",
            "site:cargurus.com"
    );

    public List<String> plan(SearchRequest request) {
        String vehicle = join(request.make(), request.model());
        if (vehicle.isBlank()) vehicle = "used car";

        List<String> core = new ArrayList<>();
        core.add(vehicle);
        core.add("for sale");
        if (request.minYear() != null || request.maxYear() != null) {
            if (request.minYear() != null && request.maxYear() != null) {
                core.add(request.minYear() + ".." + request.maxYear());
            } else if (request.minYear() != null) {
                core.add(String.valueOf(request.minYear()));
            } else {
                core.add(String.valueOf(request.maxYear()));
            }
        }
        if (request.usState() != null && !request.usState().isBlank()) core.add(request.usState());
        if (request.usZipCode() != null && !request.usZipCode().isBlank()) core.add(request.usZipCode());
        if (request.fuel() != null && !request.fuel().isEmpty()) core.add(String.join(" ", request.fuel()));
        if (request.transmission() != null && !request.transmission().isBlank()) core.add(request.transmission());

        String primary = String.join(" ", core);
        String detailIntent = vehicle + " " + yearHint(request) + " vehicle listing details price mileage VIN";
        String priceIntent = vehicle + " for sale under $" + request.budgetAmount().toPlainString()
                + (request.usState() == null || request.usState().isBlank() ? "" : " " + request.usState());

        List<String> variants = List.of(primary, detailIntent, priceIntent);
        List<String> queries = new ArrayList<>();
        for (String marketplace : MARKETPLACES) {
            for (String variant : variants) {
                queries.add((marketplace + " " + variant).trim());
            }
        }
        return List.copyOf(queries);
    }

    private String yearHint(SearchRequest request) {
        if (request.minYear() != null && request.maxYear() != null) {
            return request.minYear() + ".." + request.maxYear();
        }
        if (request.minYear() != null) return String.valueOf(request.minYear());
        if (request.maxYear() != null) return String.valueOf(request.maxYear());
        return "";
    }

    private String join(String make, String model) {
        return ((make == null ? "" : make.trim()) + " " + (model == null ? "" : model.trim()))
                .trim().toLowerCase(Locale.ROOT);
    }
}
