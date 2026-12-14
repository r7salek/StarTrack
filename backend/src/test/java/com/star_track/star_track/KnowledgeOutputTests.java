package com.star_track.star_track;

import com.star_track.star_track.starTrack.dto.OutputRowsResponse;
import com.star_track.star_track.starTrack.model.OutputRows;
import com.star_track.star_track.starTrack.service.KnowledgeOutputValidation;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class KnowledgeOutputTests {
    @Test void individualPublicationCountsAreAuthoritativeAndReferencesOptional() {
        var row = row("academic-publication");
        row.setOutputQuantity(1L);
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(row, true));
        row.setOutputQuantity(2L);
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(row, true));
    }

    @Test void aggregateCountsAndHistoricRowsKeepTheirMeaning() {
        var historic = new OutputRowsResponse(null, "Academic publications", null, 12L, "Historic summary");
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(historic, true));
        var event = row("event");
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(event, false));
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(event, true));
        event.setOutputQuantity(0L);
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(event, true));
        event.setOutputQuantity(-1L);
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(event, false));
    }

    @Test void financialOutputsAcceptDecimalGbpAndRejectLossyAmounts() {
        var row = row("commercial-investment");
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(row, true));
        row.setAmount(new BigDecimal("1200.25"));
        row.setCurrency("GBP");
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(row, true));
        for (String invalid : new String[]{"-0.01", "1.001", "100000000000000000"}) {
            row.setAmount(new BigDecimal(invalid));
            assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(row, false));
        }
        row.setAmount(new BigDecimal("1"));
        row.setCurrency("USD");
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(row, false));
        row.setCurrency("GBP");
        row.setOutputQuantity(1L);
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(row, false));
    }

    @Test void patentAndPolicyNeedCategorySpecificDetailsOnlyOnCompletion() {
        var patent = row("patent");
        patent.setOutputQuantity(1L);
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(patent, false));
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(patent, true));
        patent.setStatus("Granted");
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(patent, true));
        var policy = row("policy");
        policy.setOutputQuantity(1L);
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(policy, true));
        policy.setScope("National");
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(policy, true));
    }

    @Test void invalidLinksUnknownTypesAndInappropriateAmountsAreRejected() {
        var row = row("other");
        row.setOutputQuantity(1L);
        for (String link : new String[]{"javascript:alert(1)", "/relative", "https://", "not a url"}) {
            row.setLink(link);
            assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(row, false));
        }
        row.setLink("https://example.org/evidence");
        assertDoesNotThrow(() -> KnowledgeOutputValidation.validate(row, true));
        row.setAmount(BigDecimal.ONE);
        row.setCurrency("GBP");
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(row, false));
        row.setAmount(null);
        row.setOutputType("invented");
        assertThrows(ApiRequestException.class, () -> KnowledgeOutputValidation.validate(row, false));
    }

    @Test void outputDetailsRoundTripAndCopyWithoutChangingSnapshotIdentity() {
        var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
        var row = row("academic-publication");
        row.setOutputQuantity(1L);
        row.setReference("10.1234/example");
        row.setOutputDate(LocalDate.of(2026, 10, 2));
        row.setLink("https://doi.org/10.1234/example");
        var restored = mapper.readValue(mapper.writeValueAsString(row), OutputRowsResponse.class);
        assertEquals(row, restored);
        OutputRows entity = new OutputRows();
        org.springframework.beans.BeanUtils.copyProperties(row, entity, "id");
        OutputRows copy = new OutputRows();
        org.springframework.beans.BeanUtils.copyProperties(entity, copy, "id", "projectCreate");
        assertEquals("10.1234/example", copy.getReference());
        assertEquals(LocalDate.of(2026, 10, 2), copy.getOutputDate());
        assertEquals(1L, copy.getOutputQuantity());
        assertNull(copy.getId());
        for (String date : new String[]{"2026-02-30", "2026-13-01", "bad-date"}) {
            assertThrows(RuntimeException.class, () -> mapper.readValue("{\"outputDate\":\"" + date + "\"}", OutputRowsResponse.class));
        }
    }

    @Test void largeAmountsUseExactDecimalStringsInApiResponses() {
        var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
        var row = row("commercial-investment");
        row.setAmount(new BigDecimal("99999999999999999.99"));
        row.setCurrency("GBP");
        var json = mapper.valueToTree(row);
        assertTrue(json.get("amount").isString());
        assertEquals("99999999999999999.99", json.get("amount").asString());
        assertEquals(row.getAmount(), mapper.treeToValue(json, OutputRowsResponse.class).getAmount());
    }

    private static OutputRowsResponse row(String type) {
        var row = new OutputRowsResponse();
        row.setOutputType(type);
        row.setTitle("Synthetic outcome");
        return row;
    }
}
