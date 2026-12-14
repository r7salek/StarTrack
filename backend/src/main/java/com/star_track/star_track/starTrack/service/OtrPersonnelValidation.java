package com.star_track.star_track.starTrack.service;

import com.star_track.star_track.starTrack.dto.otrRowsResponse;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

public final class OtrPersonnelValidation {
    private static final Set<String> ROLES = Set.of("project-manager", "programme-manager", "research-facilitator",
            "regulatory-adviser", "quality-adviser", "ppie-adviser", "partnerships-liaison", "project-administrator",
            "portfolio-adviser", "digital-ai-adviser", "clinical-translation-adviser", "commercialisation-adviser",
            "impact-evaluation-adviser", "other");
    private static final Set<String> SOURCES = Set.of("project-grant", "otr-internal", "external", "other");
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{M}]+(?:[ '\u2019\\-][\\p{L}\\p{M}]+)*");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");

    private OtrPersonnelValidation() {}

    public static void validate(otrRowsResponse row, boolean complete) {
        if (row.getInvolvementType() == null) {
            if (row.getRoles() != null || row.getRoleOther() != null || row.getFundingSource() != null
                    || row.getFundingSourceOther() != null || row.getFundingReference() != null
                    || row.getAllocatedAmount() != null || row.getCurrency() != null || row.getFte() != null
                    || row.getInvolvementStartDate() != null || row.getInvolvementEndDate() != null) {
                fail("OTR involvement type is required");
            }
            return;
        }
        if (!"personnel".equals(row.getInvolvementType())) fail("Unknown OTR involvement type");
        if (present(row.getOtrRole()) || present(row.getOtrFunding()) || row.getOtrDate() != null) {
            fail("Personnel allocations cannot contain legacy role, funding or date fields");
        }
        for (String value : new String[]{row.getOtrTeamMember(), row.getOtrOtherInfo(), row.getRoleOther(),
                row.getFundingSourceOther(), row.getFundingReference()}) {
            if (value != null && value.codePointCount(0, value.length()) > 255) fail("OTR text fields cannot exceed 255 characters");
        }
        if (present(row.getOtrTeamMember()) && !NAME.matcher(row.getOtrTeamMember().strip()).matches()) {
            fail("OTR member names must contain letters, spaces, apostrophes or hyphens");
        }
        var roles = row.getRoles();
        if (roles != null && (roles.stream().anyMatch(role -> role == null || !ROLES.contains(role))
                || new HashSet<>(roles).size() != roles.size())) fail("Choose distinct valid OTR roles");
        if (row.getFundingSource() != null && !SOURCES.contains(row.getFundingSource())) fail("Choose a valid OTR funding source");
        if (row.getCurrency() != null && !"GBP".equals(row.getCurrency())) fail("OTR allocations must use GBP");
        if (row.getAllocatedAmount() != null) {
            decimal(row.getAllocatedAmount(), MAX_AMOUNT, "Enter a nonnegative OTR allocation with at most two decimal places");
            if (!"GBP".equals(row.getCurrency())) fail("OTR allocations must use GBP");
        }
        if (row.getFte() != null) decimal(row.getFte(), BigDecimal.ONE, "Enter an FTE from zero to one with at most two decimal places");
        for (var date : new java.time.LocalDate[]{row.getInvolvementStartDate(), row.getInvolvementEndDate()}) {
            if (date != null && (date.getYear() < 1 || date.getYear() > 9999)) fail("Enter a valid four-digit OTR involvement date");
        }
        if (row.getInvolvementStartDate() != null && row.getInvolvementEndDate() != null
                && row.getInvolvementEndDate().isBefore(row.getInvolvementStartDate())) fail("OTR end date cannot precede start date");
        if (complete) {
            required(row.getOtrTeamMember(), "OTR member name");
            if (roles == null || roles.isEmpty()) fail("Choose at least one OTR role");
            if (roles.contains("other")) required(row.getRoleOther(), "Other OTR role");
            required(row.getFundingSource(), "OTR funding source");
            if ("other".equals(row.getFundingSource())) required(row.getFundingSourceOther(), "Other OTR funding source");
            if (row.getAllocatedAmount() == null) fail("Total OTR allocation is required");
            if (row.getInvolvementStartDate() == null || row.getInvolvementEndDate() == null) fail("OTR involvement start and end dates are required");
        }
    }

    private static void decimal(BigDecimal value, BigDecimal maximum, String message) {
        if (value.signum() < 0 || value.compareTo(maximum) > 0 || value.stripTrailingZeros().scale() > 2) fail(message);
    }

    private static void required(String value, String label) { if (!present(value)) fail(label + " is required"); }
    private static boolean present(String value) { return value != null && !value.isBlank(); }
    private static void fail(String message) { throw new ApiRequestException(message); }
}
