package com.star_track.star_track;

import com.star_track.star_track.starTrack.dto.*;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import com.star_track.star_track.starTrack.service.ProjectInputValidation;
import org.junit.jupiter.api.Test;
import java.util.Date;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ProjectInputValidationTests {
    @Test void datesRejectCalendarRolloverAtTheJsonBoundary() {
        var mapper = tools.jackson.databind.json.JsonMapper.builder().build();
        for (String invalid : List.of("2026-02-30", "2026-13-01", "2025-02-29", "not-a-date")) {
            assertThrows(RuntimeException.class, () -> mapper.readValue(
                    "{\"fundingOverviewStartDate\":\"" + invalid + "\"}", FundingOverviewRowsResponse.class));
        }
        assertDoesNotThrow(() -> mapper.readValue("{\"fundingOverviewStartDate\":\"2024-02-29\"}", FundingOverviewRowsResponse.class));
    }
    @Test void draftRequiresOnlyNameAndValidSuppliedValues() {
        ProjectCreateDTO draft = draft();
        assertDoesNotThrow(() -> ProjectInputValidation.validate(draft, false));
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(draft, true));
        draft.setProjectName(" ");
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(draft, false));
    }

    @Test void personalNamesAcceptInternationalLettersButNotDigits() {
        ProjectCreateDTO draft = draft();
        draft.setFirstNamePI("Élodie");
        draft.setLastNamePI("O'Neill-Sánchez");
        assertDoesNotThrow(() -> ProjectInputValidation.validate(draft, false));
        draft.setFirstNamePI("Tester1");
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(draft, false));
    }

    @Test void nestedEmailCannotBypassDraftValidation() {
        ProjectCreateDTO draft = draft();
        GroupMemberRowsResponse member = new GroupMemberRowsResponse();
        member.setEmailPostDoc("not-an-email");
        draft.setGroupMemberRows(List.of(member));
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(draft, false));
        member.setEmailPostDoc("researcher+pilot@example.org");
        assertDoesNotThrow(() -> ProjectInputValidation.validate(draft, false));
    }

    @Test void fundingDatesAndAmountsAreCheckedEvenInDrafts() {
        ProjectCreateDTO draft = draft();
        FundingOverviewRowsResponse funding = new FundingOverviewRowsResponse();
        draft.setFundingOverviewRows(List.of(funding));
        funding.setFundingOverviewStartDate(new Date(2000));
        funding.setFundingOverviewEndDate(new Date(1000));
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(draft, false));
        funding.setFundingOverviewEndDate(new Date(3000));
        funding.setValueOverview(-1);
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(draft, false));
        funding.setValueOverview(0);
        assertDoesNotThrow(() -> ProjectInputValidation.validate(draft, false));
    }

    @Test void outputCountsCannotBeNegativeAndConfirmationsAreNotRequired() {
        ProjectCreateDTO draft = draft();
        OutputRowsResponse output = new OutputRowsResponse();
        output.setOutput("Publications");
        output.setOutputQuantity(-1L);
        draft.setOutputRows(List.of(output));
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(draft, false));
        output.setOutputQuantity(0L);
        assertDoesNotThrow(() -> ProjectInputValidation.validate(draft, false));
    }

    static ProjectCreateDTO draft() {
        ProjectCreateDTO dto = new ProjectCreateDTO();
        dto.setProjectName("Product 123");
        dto.setGroupMemberRows(List.of());
        dto.setSubContractorsRows(List.of());
        dto.setPpiRows(List.of());
        dto.setOutputRows(List.of());
        dto.setCollaborationRows(List.of());
        dto.setExternalAdvisorsRows(List.of());
        dto.setFundingRows(List.of());
        dto.setFundingOverviewRows(List.of());
        dto.setOtrRows(List.of());
        return dto;
    }
}
