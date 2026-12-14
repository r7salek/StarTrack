package com.star_track.star_track.starTrack.service;

import com.star_track.star_track.starTrack.dto.*;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;

public final class ProjectInputValidation {
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{M}]+(?:[ '\u2019\\-][\\p{L}\\p{M}]+)*");
    private static final String EMAIL_ATOM = "[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+";
    private static final String EMAIL_LABEL = "[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?";
    private static final Pattern EMAIL = Pattern.compile("^(?=.{1,64}@)" + EMAIL_ATOM
            + "(?:\\." + EMAIL_ATOM + ")*@" + EMAIL_LABEL + "(?:\\." + EMAIL_LABEL + ")+$");
    private static final String OTHER = "Other (please specify)";

    private ProjectInputValidation() {}

    public static void validate(ProjectCreateDTO dto, boolean complete) {
        if (dto == null) fail("Project details are required");
        required(dto.getProjectName(), "Project/Product name");
        textLengths(dto);
        name(dto.getFirstNamePI());
        name(dto.getLastNamePI());
        email(dto.getEmailPI());
        name(dto.getTtoContractName());
        email(dto.getTtoContractEmail());
        rows(dto.getPpiRows());
        rows(dto.getOtrRows()).forEach(row -> OtrPersonnelValidation.validate(row, complete));
        rows(dto.getFundingRows());
        rows(dto.getGroupMemberRows()).forEach(row -> {
            name(row.getFirstNamePostDoc());
            name(row.getLastNamePostDoc());
            email(row.getEmailPostDoc());
            if (complete && "Other".equals(row.getPositionPostDoc())) fail("Enter the other position");
        });
        rows(dto.getCollaborationRows()).forEach(row -> email(row.getCollaborationEmail()));
        rows(dto.getSubContractorsRows()).forEach(row -> email(row.getSubContractorsEmail()));
        rows(dto.getExternalAdvisorsRows()).forEach(row -> {
            name(row.getExternalAdvisorsName());
            email(row.getExternalAdvisorsEmail());
        });
        rows(dto.getOutputRows()).forEach(row -> KnowledgeOutputValidation.validate(row, complete));
        rows(dto.getFundingOverviewRows()).forEach(row -> {
            nonnegative(row.getValueOverview());
            ordered(row.getFundingOverviewStartDate(), row.getFundingOverviewEndDate());
            if (complete) {
                requiredSelection(row.getFundingOverview(), "Funder");
                if (row.getFundingOverview().contains(OTHER)) required(row.getFundingOverviewOther(), "Other funder");
                required(row.getSchemeOverview(), "Scheme (based on Funder)");
                if (OTHER.equals(row.getSchemeOverview())) required(row.getSchemeOverviewOther(), "Other scheme");
            }
        });
        if (complete) {
            required(dto.getFirstNamePI(), "PI first name");
            required(dto.getLastNamePI(), "PI last name");
            required(dto.getEmailPI(), "PI email");
            required(dto.getDepartmentPI(), "PI department");
            required(dto.getCrsidPI(), "PI CRSid");
            requiredSelection(dto.getModality(), "Modality");
            requiredSelection(dto.getAreaOfExpertise(), "Research field");
            if (dto.getModality().contains(OTHER)) required(dto.getModalityOther(), "Other modality");
            if (dto.getAreaOfExpertise().contains(OTHER)) required(dto.getAreaOfExpertiseOther(), "Other research field");
            if (rows(dto.getFundingOverviewRows()).isEmpty()) fail("Primary funding is required");
            if (rows(dto.getCollaborationRows()).isEmpty()) fail("Select a collaborator category, or None");
            rows(dto.getCollaborationRows()).forEach(row -> required(row.getCollaboration(), "Collaborator category"));
        }
    }

    private static void textLengths(ProjectCreateDTO dto) {
        shortText(dto.getProjectName(), dto.getFirstNamePI(), dto.getLastNamePI(), dto.getEmailPI(),
                dto.getDepartmentPI(), dto.getCrsidPI(), dto.getOtherInforPI(), dto.getTtoContractName(),
                dto.getTtoContractEmail(), dto.getTtoContractOtherInfo(), dto.getModalityOther(),
                dto.getAreaOfExpertiseOther(), dto.getReadiness(), dto.getApplyValue());
        selectionLength(dto.getModality());
        selectionLength(dto.getAreaOfExpertise());
        rows(dto.getGroupMemberRows()).forEach(row -> shortText(row.getFirstNamePostDoc(),
                row.getLastNamePostDoc(), row.getEmailPostDoc(), row.getDepartmentPostDoc(),
                row.getPositionPostDoc(), row.getCrsidPostDoc(), row.getOtherInforPostDoc()));
        rows(dto.getCollaborationRows()).forEach(row -> shortText(row.getCollaboration(),
                row.getCollaborationName(), row.getCollaborationEmail(), row.getCollaborationLocation(),
                row.getCollaborationOtherInfo()));
        rows(dto.getSubContractorsRows()).forEach(row -> shortText(row.getSubContractorsName(),
                row.getSubContractorsEmail(), row.getSubContractorsExpertise(),
                row.getSubContractorsOrganisation(), row.getSubContractorsOtherInfo()));
        rows(dto.getExternalAdvisorsRows()).forEach(row -> shortText(row.getExternalAdvisorsName(),
                row.getExternalAdvisorsEmail(), row.getExternalAdvisorsOrganisation(),
                row.getExternalAdvisorsExpertise(), row.getExternalAdvisorsOutcome()));
        rows(dto.getPpiRows()).forEach(row -> shortText(row.getPpiContact(), row.getPpiGroup(), row.getPpiOutcome()));
        rows(dto.getOtrRows()).forEach(row -> shortText(row.getOtrTeamMember(), row.getOtrRole(),
                row.getOtrFunding(), row.getOtrOtherInfo()));
        rows(dto.getOutputRows()).forEach(row -> shortText(row.getOutput(), row.getConfirmation()));
        rows(dto.getFundingOverviewRows()).forEach(row -> {
            selectionLength(row.getFundingOverview());
            shortText(row.getFundingOverviewOther(), row.getFundingOverviewNIHR(), row.getFundingOverviewNIHROther(),
                    row.getFundingOverviewUKRIMRC(), row.getFundingOverviewUKRIMRCOther(),
                    row.getFundingOverviewWellcomeTrust(), row.getFundingOverviewWellcomeTrustOther(),
                    row.getSchemeOverview(), row.getSchemeOverviewOther(), row.getGrantNumberOverview(),
                    row.getWorktribeNumberOverview());
        });
        rows(dto.getFundingRows()).forEach(row -> {
            selectionLength(row.getFunding());
            shortText(row.getFundingOther(), row.getFundingNIHR(), row.getFundingNIHROther(),
                    row.getFundingUKRIMRC(), row.getFundingUKRIMRCOther(), row.getFundingWellcomeTrust(),
                    row.getFundingWellcomeTrustOther(), row.getScheme(), row.getSchemeOther(),
                    row.getGrantNumber(), row.getWorktribeNumber());
        });
    }

    private static void shortText(String... values) {
        for (String value : values) {
            if (value != null && value.codePointCount(0, value.length()) > 255) {
                fail("Short text fields cannot exceed 255 characters");
            }
        }
    }

    private static void selectionLength(List<String> values) {
        // Snapshot storage uses the list's bracketed representation, including separators.
        shortText(String.valueOf(values));
    }

    private static <T> List<T> rows(List<T> rows) {
        if (rows == null || rows.stream().anyMatch(java.util.Objects::isNull)) fail("Project collections must contain valid rows");
        return rows;
    }

    private static void name(String value) {
        if (present(value) && !NAME.matcher(value.strip()).matches()) fail("Personal names must contain letters, spaces, apostrophes or hyphens");
    }

    private static void email(String value) {
        if (present(value) && (value.length() > 254 || !EMAIL.matcher(value).matches())) fail("Enter a valid email address");
    }

    private static void nonnegative(Number value) {
        if (value != null && value.longValue() < 0) fail("Amounts and counts cannot be negative");
    }

    private static void ordered(Date start, Date end) {
        if (start != null && end != null && end.before(start)) fail("End date cannot precede start date");
    }

    private static void requiredSelection(List<String> values, String label) {
        if (values == null || values.isEmpty() || values.stream().anyMatch(value -> !present(value))) fail(label + " is required");
    }

    private static void required(String value, String label) {
        if (!present(value)) fail(label + " is required");
    }

    private static boolean present(String value) { return value != null && !value.isBlank(); }
    private static void fail(String message) { throw new ApiRequestException(message); }
}
