package dev.carhunter.service;

import dev.carhunter.domain.SearchRequest;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds complementary marketplace searches aimed at individual retail vehicle detail pages.
 * Title evidence is deliberately checked after discovery, not used as a discovery prerequisite.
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
        String fuel = request.fuel() == null || request.fuel().isEmpty()
                ? "" : String.join(" ", request.fuel());
        String transmission = blankToEmpty(request.transmission());
        String location = join(request.usState(), request.usZipCode());
        String years = yearHint(request);
        String budget = request.budgetAmount() == null ? "" : "under $" + request.budgetAmount().toPlainString();

        String primary = join(vehicle, fuel, transmission, years, "used for sale", location, budget);
        String exactVehicle = quoteVehicle(vehicle, fuel);
        String detailIntent = join(exactVehicle, years, "individual vehicle listing VIN mileage price");
        String dealerInventoryIntent = join(exactVehicle, years, "dealer inventory vehicle details stock number VIN", location);
        String priceIntent = join(exactVehicle, years, "used vehicle for sale", budget, "mileage", location);

        List<String> variants = List.of(primary, detailIntent, dealerInventoryIntent, priceIntent);
        List<String> queries = new ArrayList<>();
        for (String marketplace : MARKETPLACES) {
            for (String variant : variants) {
                queries.add((marketplace + " " + variant).trim().replaceAll("\\s+", " "));
            }
        }
        return List.copyOf(queries);
    }

    private String quoteVehicle(String vehicle, String fuel) {
        String name = join(vehicle, fuel);
        return name.isBlank() ? "\"used car\"" : "\"" + name + "\"";
    }

    private String yearHint(SearchRequest request) {
        if (request.minYear() != null && request.maxYear() != null) {
            return request.minYear() + " " + request.maxYear();
        }
        if (request.minYear() != null) return String.valueOf(request.minYear());
        if (request.maxYear() != null) return String.valueOf(request.maxYear());
        return "";
    }

    private String join(String... values) {
        return java.util.Arrays.stream(values)
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .reduce((left, right) -> left + " " + right)
                .orElse("");
    }

    private String blankToEmpty(String value) {
        return value == null ? "" : value;
    }
}
