package dev.carhunter.service;

import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Fetches public marketplace pages without browser automation or access-control bypass.
 * A page that blocks automated access is treated as unavailable, never as clean.
 */
@Component
public class ListingPageVerifier {
    private static final Set<String> ALLOWED_HOSTS = Set.of(
            "cars.com", "www.cars.com", "autotrader.com", "www.autotrader.com",
            "cargurus.com", "www.cargurus.com");
    private static final int MAX_RESPONSE_BYTES = 2 * 1024 * 1024;
    private static final int MAX_VISIBLE_TEXT_CHARS = 16_000;
    private static final Pattern NON_VISIBLE = Pattern.compile(
            "(?is)<(script|style|noscript|svg|template)[^>]*>.*?</\\1>|<!--.*?-->");
    private static final Pattern TAGS = Pattern.compile("(?s)<[^>]+>");
    private static final Pattern VIN = Pattern.compile("\\b[A-HJ-NPR-Z0-9]{17}\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern YEAR = Pattern.compile("\\b(?:19[89]\\d|20[0-3]\\d)\\b");
    private static final Pattern PRICE = Pattern.compile("(?:\\$\\s?\\d{1,3}(?:,\\d{3})+|\\$\\s?\\d{4,6}|\\bUSD\\s?\\d{4,6}\\b)", Pattern.CASE_INSENSITIVE);
    private static final Pattern MILEAGE = Pattern.compile("\\b\\d{1,3}(?:,\\d{3})*\\s?(?:miles|mi)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern VEHICLE_ATTRIBUTE = Pattern.compile(
            "\\b(?:mileage|odometer|transmission|drivetrain|fuel type|stock number|vehicle details|vehicle history|engine|for sale)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final List<String> MARKETPLACE_ERROR_MARKERS = List.of(
            "page unavailable", "site is currently unavailable", "currently unavailable",
            "temporarily unavailable", "incident number", "access denied", "request blocked",
            "verify you are human", "unusual traffic", "captcha", "service unavailable",
            "our engineers will investigate your issue");
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /**
     * Retrieves bounded visible text from an approved marketplace page.
     * Redirects, challenges, non-HTML responses and oversized pages are not followed or bypassed.
     */
    public PageInspection inspect(String listingUrl) {
        try {
            URI uri = URI.create(listingUrl);
            if (!isApprovedUri(uri)) {
                return PageInspection.failed("Listing URL is outside the approved HTTPS marketplace hosts.");
            }
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "CarHunter/0.3 public listing evidence reader")
                    .header("Accept", "text/html")
                    .GET().build();
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() < 200 || response.statusCode() >= 300) {
                    return PageInspection.failed("Listing page could not be fetched (HTTP " + response.statusCode() + ").");
                }
                String contentType = response.headers().firstValue("content-type").orElse("");
                if (!contentType.toLowerCase(Locale.ROOT).contains("text/html")) {
                    return PageInspection.failed("Marketplace response was not an HTML listing page.");
                }
                byte[] bytes = readBounded(body, MAX_RESPONSE_BYTES);
                if (bytes == null) {
                    return PageInspection.failed("Marketplace HTML exceeded the 2 MiB inspection limit.");
                }
                String html = new String(bytes, StandardCharsets.UTF_8);
                String visibleText = NON_VISIBLE.matcher(html).replaceAll(" ");
                visibleText = TAGS.matcher(visibleText).replaceAll(" ");
                visibleText = decodeBasicEntities(visibleText).replaceAll("\\s+", " ").trim();
                if (visibleText.length() > MAX_VISIBLE_TEXT_CHARS) {
                    visibleText = visibleText.substring(0, MAX_VISIBLE_TEXT_CHARS);
                }
                if (visibleText.isBlank()) {
                    return PageInspection.failed("Marketplace HTML contained no extractable visible text.");
                }
                String contentRejection = listingContentRejection(visibleText);
                if (contentRejection != null) {
                    return PageInspection.failed(contentRejection);
                }
                return new PageInspection(true, visibleText, "Vehicle listing content extracted.", Instant.now());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return PageInspection.failed("Listing inspection was interrupted.");
        } catch (Exception ex) {
            return PageInspection.failed("Listing page could not be inspected: " + ex.getClass().getSimpleName() + ".");
        }
    }

    /**
     * Returns a failure reason when visible HTML is a marketplace error page or lacks
     * enough independent vehicle-specific signals to be treated as an individual listing.
     * Package-private so the content gate can be tested without live marketplace requests.
     */
    String listingContentRejection(String visibleText) {
        String normalized = normalize(visibleText);
        if (normalized.isBlank()) {
            return "Marketplace HTML contained no extractable visible text.";
        }
        if (MARKETPLACE_ERROR_MARKERS.stream().anyMatch(normalized::contains)) {
            return "Marketplace returned an error/unavailable page instead of a vehicle listing.";
        }

        int signals = 0;
        boolean hasVehicleIdentifier = VIN.matcher(visibleText).find() || YEAR.matcher(visibleText).find();
        if (hasVehicleIdentifier) signals++;
        if (PRICE.matcher(visibleText).find()) signals++;
        if (MILEAGE.matcher(visibleText).find()) signals++;
        if (VEHICLE_ATTRIBUTE.matcher(visibleText).find()) signals++;

        if (signals < 2) {
            return "Marketplace HTML did not contain enough vehicle-specific listing information "
                    + "(expected at least two independent signals such as year, VIN, price or mileage).";
        }
        return null;
    }

    public Verification verify(String listingUrl, String expectedQuote) {
        return verify(inspect(listingUrl), expectedQuote);
    }

    /** Verifies the quote against the exact page snapshot already inspected for SCOUT. */
    public Verification verify(PageInspection inspection, String expectedQuote) {
        if (inspection == null || !inspection.fetched()) {
            String reason = inspection == null ? "No fetched listing-page evidence was supplied." : inspection.reason();
            return Verification.failed(reason);
        }
        String normalizedPage = normalize(inspection.visibleText());
        String normalizedQuote = normalize(expectedQuote);
        if (normalizedQuote.isBlank() || !normalizedPage.contains(normalizedQuote)) {
            return Verification.failed("The seller's Clean/Clear Title quote was not found in the fetched listing page.");
        }
        return new Verification(true, "Exact title-evidence quote found in fetched listing visible text.", inspection.retrievedAt());
    }

    private boolean isApprovedUri(URI uri) {
        return "https".equalsIgnoreCase(uri.getScheme())
                && uri.getHost() != null
                && uri.getUserInfo() == null
                && (uri.getPort() == -1 || uri.getPort() == 443)
                && ALLOWED_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT));
    }

    private byte[] readBounded(InputStream input, int maxBytes) throws java.io.IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int total = 0;
        int read;
        while ((read = input.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) return null;
            output.write(buffer, 0, read);
        }
        return output.toByteArray();
    }

    private String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ").trim();
    }

    private String decodeBasicEntities(String value) {
        return value.replace("&nbsp;", " ").replace("&#160;", " ")
                .replace("&amp;", "&").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&apos;", "'")
                .replace("&lt;", "<").replace("&gt;", ">");
    }

    public record PageInspection(boolean fetched, String visibleText, String reason, Instant retrievedAt) {
        public PageInspection {
            visibleText = visibleText == null ? "" : visibleText;
            reason = reason == null ? "" : reason;
        }

        static PageInspection failed(String reason) {
            return new PageInspection(false, "", reason, Instant.now());
        }
    }

    public record Verification(boolean verified, String reason, Instant retrievedAt) {
        static Verification failed(String reason) {
            return new Verification(false, reason, Instant.now());
        }
    }
}
