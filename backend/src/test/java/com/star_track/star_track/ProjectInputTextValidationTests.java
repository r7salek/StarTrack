package com.star_track.star_track;

import com.star_track.star_track.starTrack.dto.*;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import com.star_track.star_track.starTrack.service.ProjectInputValidation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanWrapperImpl;
import java.util.List;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;

class ProjectInputTextValidationTests {
    @Test void rejectsMalformedEmailAtomsAndDomainLabels() {
        for (String email : List.of("a..b@example.org", ".a@example.org", "a.@example.org",
                "a<>@example.org", "a@-example.org", "a@example-.org", "a@exam_ple.org",
                "a@example..org", "a@localhost", "a".repeat(65) + "@example.org",
                "a@" + "b".repeat(64) + ".org")) {
            ProjectCreateDTO dto = complete();
            dto.setEmailPI(email);
            for (boolean complete : List.of(false, true)) {
                assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, complete), email);
            }
        }
    }

    @Test void acceptsPlusAddressingDotAtomsAndSubdomains() {
        for (String email : List.of("researcher+pilot@example.org", "a.b@research.example.org",
                "o'neill@example.org", "a@research-team.example.org", "a".repeat(64) + "@example.org")) {
            ProjectCreateDTO dto = complete();
            dto.setEmailPI(email);
            assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, false), email);
            assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, true), email);
        }
    }

    @Test void nestedEmailsUseTheSameRule() {
        ProjectCreateDTO dto = complete();
        GroupMemberRowsResponse member = new GroupMemberRowsResponse();
        member.setEmailPostDoc("a..b@example.org");
        dto.setGroupMemberRows(List.of(member));
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, false));
        member.setEmailPostDoc("a.b+pilot@example.org");
        assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, false));
    }

    @Test void emailTotalLengthIsLimitedTo254() {
        ProjectCreateDTO dto = complete();
        String email = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(61);
        assertEquals(254, email.length());
        dto.setEmailPI(email);
        assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, false));
        dto.setEmailPI(email + "d");
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, false));
    }

    @Test void everyPersistedRootShortTextHonoursTheColumnLimit() {
        for (String field : List.of("projectName", "firstNamePI", "lastNamePI", "departmentPI", "crsidPI",
                "otherInforPI", "ttoContractName", "ttoContractOtherInfo", "modalityOther",
                "areaOfExpertiseOther", "readiness", "applyValue")) {
            ProjectCreateDTO dto = complete();
            BeanWrapperImpl bean = new BeanWrapperImpl(dto);
            bean.setPropertyValue(field, "A".repeat(255));
            assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, false), field);
            assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, true), field);
            bean.setPropertyValue(field, "A".repeat(256));
            assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, false), field);
            assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, true), field);
            assertEquals("A".repeat(256), bean.getPropertyValue(field), "Validation must not truncate " + field);
        }
    }

    @Test void nestedShortTextHonoursTheColumnLimit() {
        checkRows("groupMemberRows", GroupMemberRowsResponse::new, List.of("firstNamePostDoc", "lastNamePostDoc",
                "departmentPostDoc", "positionPostDoc", "crsidPostDoc", "otherInforPostDoc"));
        checkRows("collaborationRows", CollaborationRowsResponse::new, List.of("collaboration", "collaborationName",
                "collaborationLocation", "collaborationOtherInfo"));
        checkRows("subContractorsRows", SubContractorsRowsResponse::new, List.of("subContractorsName",
                "subContractorsExpertise", "subContractorsOrganisation", "subContractorsOtherInfo"));
        checkRows("externalAdvisorsRows", ExternalAdvisorsRowsResponse::new, List.of("externalAdvisorsName",
                "externalAdvisorsOrganisation", "externalAdvisorsExpertise", "externalAdvisorsOutcome"));
        checkRows("ppiRows", PpiRowsResponse::new, List.of("ppiContact", "ppiGroup", "ppiOutcome"));
        checkRows("otrRows", otrRowsResponse::new, List.of("otrTeamMember", "otrRole", "otrFunding", "otrOtherInfo"));
        checkRows("outputRows", OutputRowsResponse::new, List.of("output", "confirmation"));
        checkRows("fundingOverviewRows", FundingOverviewRowsResponse::new, List.of("fundingOverviewOther",
                "fundingOverviewNIHR", "fundingOverviewNIHROther", "fundingOverviewUKRIMRC", "fundingOverviewUKRIMRCOther",
                "fundingOverviewWellcomeTrust", "fundingOverviewWellcomeTrustOther", "schemeOverview",
                "schemeOverviewOther", "grantNumberOverview", "worktribeNumberOverview"));
        checkRows("fundingRows", FundingRowsResponse::new, List.of("fundingOther", "fundingNIHR", "fundingNIHROther",
                "fundingUKRIMRC", "fundingUKRIMRCOther", "fundingWellcomeTrust", "fundingWellcomeTrustOther",
                "scheme", "schemeOther", "grantNumber", "worktribeNumber"));
    }

    @Test void selectionLimitIncludesStoredBracketsAndSeparators() {
        ProjectCreateDTO dto = complete();
        dto.setModality(List.of("A".repeat(253)));
        assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, false));
        dto.setModality(List.of("A".repeat(254)));
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, false));
        dto.setModality(List.of("A".repeat(126), "B".repeat(126)));
        assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, false));
    }

    @Test void unicodeNamesAndLongTextAreNotTruncatedOrRestrictedTo255() {
        ProjectCreateDTO dto = complete();
        dto.setFirstNamePI("Élodie");
        dto.setLastNamePI("O'Neill-Sánchez");
        dto.setBriefDescription("D".repeat(1000));
        dto.setProjectBackground("B".repeat(1000));
        dto.getFundingOverviewRows().get(0).setAimsOverview("A".repeat(1000));
        OutputRowsResponse output = new OutputRowsResponse();
        output.setOutput_description("O".repeat(1000));
        dto.setOutputRows(List.of(output));
        assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, true));
        assertEquals(1000, dto.getBriefDescription().length());
    }

    private void checkRows(String collection, Supplier<Object> factory, List<String> fields) {
        for (String field : fields) {
            ProjectCreateDTO dto = complete();
            Object row = factory.get();
            if (row instanceof FundingOverviewRowsResponse funding) {
                funding.setFundingOverview(List.of("UKRI"));
                funding.setSchemeOverview("MRC DPFS");
            }
            if (row instanceof CollaborationRowsResponse collaboration) collaboration.setCollaboration("None");
            new BeanWrapperImpl(dto).setPropertyValue(collection, List.of(row));
            BeanWrapperImpl bean = new BeanWrapperImpl(row);
            bean.setPropertyValue(field, "A".repeat(255));
            assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, false), field);
            assertDoesNotThrow(() -> ProjectInputValidation.validate(dto, true), field);
            bean.setPropertyValue(field, "A".repeat(256));
            assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, false), field);
            assertThrows(ApiRequestException.class, () -> ProjectInputValidation.validate(dto, true), field);
        }
    }

    private ProjectCreateDTO complete() {
        ProjectCreateDTO dto = ProjectInputValidationTests.draft();
        dto.setFirstNamePI("Synthetic");
        dto.setLastNamePI("Researcher");
        dto.setEmailPI("researcher@example.org");
        dto.setDepartmentPI("Research");
        dto.setCrsidPI("test123");
        dto.setModality(List.of("Diagnostic"));
        dto.setAreaOfExpertise(List.of("Research"));
        FundingOverviewRowsResponse funding = new FundingOverviewRowsResponse();
        funding.setFundingOverview(List.of("UKRI"));
        funding.setSchemeOverview("MRC DPFS");
        dto.setFundingOverviewRows(List.of(funding));
        CollaborationRowsResponse collaboration = new CollaborationRowsResponse();
        collaboration.setCollaboration("None");
        dto.setCollaborationRows(List.of(collaboration));
        return dto;
    }
}
