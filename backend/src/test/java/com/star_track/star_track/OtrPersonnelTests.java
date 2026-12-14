package com.star_track.star_track;

import com.star_track.star_track.starTrack.dto.otrRowsResponse;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import com.star_track.star_track.starTrack.model.OtrRows;
import com.star_track.star_track.starTrack.model.OtrRolesConverter;
import com.star_track.star_track.starTrack.service.OtrPersonnelValidation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OtrPersonnelTests {
    @Test void historicalRecordsKeepFreeTextAndRejectUndiscriminatedNewFields() {
        var row = new otrRowsResponse(1L, "Legacy 123", "Historic role", "Historic support", new java.util.Date(0), "Historic note");
        assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, true));
        var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
        assertEquals("Historic support", mapper.valueToTree(row).get("otrFunding").asString());
        row.setRoles(List.of());
        assertInvalid(row);
        row.setRoles(null);
        row.setCurrency("GBP");
        assertInvalid(row);
    }

    @Test void incompleteDraftsAreAllowedButFinalEntriesNeedRequiredFields() {
        var row = new otrRowsResponse();
        row.setInvolvementType("personnel");
        assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, false));
        assertThrows(ApiRequestException.class, () -> OtrPersonnelValidation.validate(row, true));
        assertDoesNotThrow(() -> OtrPersonnelValidation.validate(complete(), true));
        var incomplete = complete();
        incomplete.setAllocatedAmount(null);
        assertDoesNotThrow(() -> OtrPersonnelValidation.validate(incomplete, false));
        assertThrows(ApiRequestException.class, () -> OtrPersonnelValidation.validate(incomplete, true));
    }

    @Test void rolesAndSourcesUseControlledIdsIncludingAllFutureRoles() {
        var row = complete();
        row.setRoles(List.of("project-manager", "programme-manager", "research-facilitator", "regulatory-adviser",
                "quality-adviser", "ppie-adviser", "partnerships-liaison", "project-administrator", "portfolio-adviser",
                "digital-ai-adviser", "clinical-translation-adviser", "commercialisation-adviser", "impact-evaluation-adviser"));
        assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, true));
        for (List<String> roles : List.of(List.of("invented"), List.of("project-manager", "project-manager"))) {
            row.setRoles(roles);
            assertInvalid(row);
        }
        row.setRoles(java.util.Arrays.asList((String) null));
        assertInvalid(row);
        row.setRoles(List.of("other"));
        assertThrows(ApiRequestException.class, () -> OtrPersonnelValidation.validate(row, true));
        row.setRoleOther("Specialist adviser");
        for (String source : List.of("project-grant", "otr-internal", "external")) {
            row.setFundingSource(source);
            assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, true));
        }
        row.setFundingSource("other");
        assertThrows(ApiRequestException.class, () -> OtrPersonnelValidation.validate(row, true));
        row.setFundingSourceOther("Department support");
        assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, true));
        row.setFundingSource("invented");
        assertInvalid(row);
        row.setInvolvementType("invented");
        assertInvalid(row);
    }

    @Test void eachRequiredPersonnelFieldIsCheckedAtFinalSave() {
        List<java.util.function.Consumer<otrRowsResponse>> clearRequired = List.of(
                row -> row.setOtrTeamMember(null), row -> row.setRoles(null), row -> row.setRoles(List.of()),
                row -> row.setFundingSource(null), row -> row.setAllocatedAmount(null),
                row -> row.setInvolvementStartDate(null), row -> row.setInvolvementEndDate(null));
        for (var clear : clearRequired) {
            var row = complete();
            clear.accept(row);
            assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, false));
            assertThrows(ApiRequestException.class, () -> OtrPersonnelValidation.validate(row, true));
        }
    }

    @Test void totalsAndFteRejectNegativeOversizedOrOverpreciseValues() {
        var row = complete();
        for (String invalid : List.of("-0.01", "1.001", "100000000000000000")) {
            row.setAllocatedAmount(new BigDecimal(invalid));
            assertInvalid(row);
        }
        row.setAllocatedAmount(BigDecimal.ZERO);
        for (String invalid : List.of("-0.01", "1.01", "0.001")) {
            row.setFte(new BigDecimal(invalid));
            assertInvalid(row);
        }
        for (String valid : List.of("0", "0.20", "1")) {
            row.setFte(new BigDecimal(valid));
            assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, true));
        }
        row.setCurrency("USD");
        assertInvalid(row);
    }

    @Test void datesAreIndependentOrderedAndStrictlyParsed() {
        var row = complete();
        row.setInvolvementStartDate(LocalDate.of(2031, 1, 1));
        row.setInvolvementEndDate(LocalDate.of(2033, 1, 1));
        assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, true));
        row.setInvolvementEndDate(LocalDate.of(2030, 1, 1));
        assertInvalid(row);
        row.setInvolvementStartDate(LocalDate.of(0, 1, 1));
        assertInvalid(row);
        row.setInvolvementStartDate(LocalDate.of(2030, 1, 1));
        row.setInvolvementEndDate(LocalDate.of(10000, 1, 1));
        assertInvalid(row);
        var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
        for (String field : List.of("involvementStartDate", "involvementEndDate")) {
            for (String invalid : List.of("2026-02-30", "2026-13-01", "bad-date")) {
                assertThrows(RuntimeException.class, () -> mapper.readValue("{\"" + field + "\":\"" + invalid + "\"}", otrRowsResponse.class));
            }
        }
    }

    @Test void newNamesAndShortTextAreValidatedWithoutMixingLegacyFields() {
        var row = complete();
        row.setOtrTeamMember("Alex2 Smith");
        assertInvalid(row);
        row.setOtrTeamMember("Renée O’Connor-Smith");
        assertDoesNotThrow(() -> OtrPersonnelValidation.validate(row, true));
        row.setFundingReference("x".repeat(256));
        assertInvalid(row);
        row.setFundingReference(null);
        row.setOtrFunding("Legacy support");
        assertInvalid(row);
    }

    @Test void decimalStringsAndDatesRoundTripWithoutPrecisionLoss() {
        var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
        var row = complete();
        row.setAllocatedAmount(new BigDecimal("99999999999999999.99"));
        row.setFte(new BigDecimal("0.20"));
        var json = mapper.valueToTree(row);
        assertTrue(json.get("allocatedAmount").isString());
        assertEquals("99999999999999999.99", json.get("allocatedAmount").asString());
        assertEquals("0.20", json.get("fte").asString());
        assertEquals("2026-10-02", json.get("involvementStartDate").asString());
        assertEquals(row, mapper.treeToValue(json, otrRowsResponse.class));
        OtrRows entity = new OtrRows();
        org.springframework.beans.BeanUtils.copyProperties(row, entity, "id");
        assertEquals("99999999999999999.99", mapper.valueToTree(entity).get("allocatedAmount").asString());
    }

    @Test void rolesAreCopiedAtDtoEntityProjectionAndDatabaseBoundaries() {
        List<String> roles = new ArrayList<>(List.of("project-manager", "regulatory-adviser"));
        var row = complete();
        row.setRoles(roles);
        roles.clear();
        row.getRoles().clear();
        assertEquals(List.of("project-manager", "regulatory-adviser"), row.getRoles());
        OtrRows entity = new OtrRows();
        org.springframework.beans.BeanUtils.copyProperties(row, entity, "id");
        entity.getRoles().clear();
        assertEquals(row.getRoles(), entity.getRoles());
        var projected = new otrRowsResponse(null, "Alex Smith", null, null, null, null, "personnel",
                roles, null, "external", null, null, BigDecimal.ONE, "GBP", null, null, null);
        roles.add("other");
        assertEquals(List.of(), projected.getRoles());
        var converter = new OtrRolesConverter();
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToEntityAttribute(null));
        assertEquals("[\"project-manager\",\"regulatory-adviser\"]", converter.convertToDatabaseColumn(row.getRoles()));
        assertEquals(row.getRoles(), converter.convertToEntityAttribute(converter.convertToDatabaseColumn(row.getRoles())));
    }

    static otrRowsResponse complete() {
        var row = new otrRowsResponse();
        row.setInvolvementType("personnel");
        row.setOtrTeamMember("Alex Smith");
        row.setRoles(List.of("project-manager"));
        row.setFundingSource("project-grant");
        row.setAllocatedAmount(new BigDecimal("12000.25"));
        row.setCurrency("GBP");
        row.setInvolvementStartDate(LocalDate.of(2026, 10, 2));
        row.setInvolvementEndDate(LocalDate.of(2028, 10, 2));
        return row;
    }

    private static void assertInvalid(otrRowsResponse row) {
        assertThrows(ApiRequestException.class, () -> OtrPersonnelValidation.validate(row, false));
    }
}
