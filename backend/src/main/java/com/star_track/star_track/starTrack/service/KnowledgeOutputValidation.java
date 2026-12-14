package com.star_track.star_track.starTrack.service;

import com.star_track.star_track.starTrack.dto.OutputRowsResponse;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import java.math.BigDecimal;
import java.net.URI;
import java.util.Set;

public final class KnowledgeOutputValidation {
    private static final Set<String> INDIVIDUAL = Set.of("academic-publication", "other-publication",
            "patent", "prototype", "product", "licence", "spinout", "policy", "partnership", "new-partner", "other");
    private static final Set<String> COUNTS = Set.of("event", "event-attendees", "public-engagement", "training", "staff");
    private static final Set<String> FINANCIAL = Set.of("commercial-investment", "other-income", "commercial-rd");
    private static final Set<String> SCOPES = Set.of("Internal", "Local or regional", "National", "International");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");

    private KnowledgeOutputValidation() {}

    public static void validate(OutputRowsResponse row, boolean complete) {
        if (row.getOutputQuantity() != null && row.getOutputQuantity() < 0) fail("Output counts cannot be negative");
        if (row.getOutputType() == null) {
            if (row.getTitle() != null || row.getReference() != null || row.getOutputDate() != null
                    || row.getLink() != null || row.getOrganisation() != null || row.getStatus() != null
                    || row.getScope() != null || row.getAmount() != null || row.getCurrency() != null) {
                fail("Knowledge output type is required");
            }
            return;
        }
        String type = row.getOutputType();
        if (!INDIVIDUAL.contains(type) && !COUNTS.contains(type) && !FINANCIAL.contains(type)) fail("Unknown knowledge output type");
        for (String value : new String[]{row.getReference(), row.getOrganisation(), row.getStatus(), row.getScope()}) {
            if (value != null && value.codePointCount(0, value.length()) > 255) fail("Output reference fields cannot exceed 255 characters");
        }
        if (INDIVIDUAL.contains(type) && !Long.valueOf(1).equals(row.getOutputQuantity())) fail("Individual outputs must have quantity one");
        if (FINANCIAL.contains(type) && row.getOutputQuantity() != null) fail("Financial outputs use an amount, not a count");
        if (row.getAmount() != null) {
            if (!FINANCIAL.contains(type) && !"licence".equals(type)) fail("This output type does not accept a financial amount");
            if (row.getAmount().signum() < 0 || row.getAmount().compareTo(MAX_AMOUNT) > 0
                    || row.getAmount().stripTrailingZeros().scale() > 2) fail("Enter a nonnegative GBP amount with at most two decimal places");
            if (!"GBP".equals(row.getCurrency())) fail("Output amounts must use GBP");
        } else if (row.getCurrency() != null && !"GBP".equals(row.getCurrency())) {
            fail("Output amounts must use GBP");
        }
        if (present(row.getLink())) {
            try {
                URI uri = new URI(row.getLink());
                if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null
                        || uri.getUserInfo() != null) fail("Enter a valid HTTP or HTTPS evidence link");
            } catch (java.net.URISyntaxException ex) {
                fail("Enter a valid HTTP or HTTPS evidence link");
            }
        }
        if (present(row.getStatus()) && (!"patent".equals(type) || !Set.of("Filed", "Granted").contains(row.getStatus()))) fail("Choose filed or granted for a patent");
        if (present(row.getScope()) && (!"policy".equals(type) || !SCOPES.contains(row.getScope()))) fail("Choose a valid policy scope");
        if (complete) {
            if (!present(row.getTitle())) fail("Knowledge output title is required");
            if (COUNTS.contains(type) && row.getOutputQuantity() == null) fail("Output count is required");
            if (FINANCIAL.contains(type) && row.getAmount() == null) fail("Output amount is required");
            if ("patent".equals(type) && !present(row.getStatus())) fail("Patent status is required");
            if ("policy".equals(type) && !present(row.getScope())) fail("Policy scope is required");
        }
    }

    private static boolean present(String value) { return value != null && !value.isBlank(); }
    private static void fail(String message) { throw new ApiRequestException(message); }
}
