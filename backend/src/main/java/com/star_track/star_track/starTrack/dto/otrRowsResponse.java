/**
 * otrRowsResponse DTO (Data Transfer Object) class
 * Transfers Office for Translational Research involvement records.
 * Represents details about team members, their roles, funding, and other relevant information.
 */

package com.star_track.star_track.starTrack.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.Date;

// Lombok annotations to reduce boilerplate code
@Data                 // Combines getter, setter, equals, hashCode, and toString methods
@NoArgsConstructor    // Generates a no-argument constructor
@ToString             // Generates a toString() method
public class otrRowsResponse {

    // Fields representing Office for Translational Research data

    /**
     * Unique identifier for the OTR row record.
     * Used to identify specific OTR entries in the system.
     */
    private Long id;

    /**
     * Name of the team member associated with the OTR entry.
     * Represents the individual contributing to the project or team.
     */
    private String otrTeamMember;

    /**
     * Role of the team member in the project or team.
     * Specifies the member's responsibilities or position within the group.
     */
    private String otrRole;

    /**
     * Details about the funding associated with the team member or role.
     * Describes the financial support provided for the specified role or team.
     */
    private String otrFunding;

    /**
     * Date associated with the OTR entry.
     * Could represent the date of allocation, assignment, or another key event.
     */
    @com.fasterxml.jackson.annotation.JsonFormat(lenient = com.fasterxml.jackson.annotation.OptBoolean.FALSE)
    private Date otrDate;

    /**
     * Additional information about the OTR entry.
     * Captures supplementary details not covered by other fields.
     */
    private String otrOtherInfo;
    private String involvementType;
    private java.util.List<String> roles;
    private String roleOther;
    private String fundingSource;
    private String fundingSourceOther;
    private String fundingReference;
    @com.fasterxml.jackson.annotation.JsonFormat(shape = com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
    private java.math.BigDecimal allocatedAmount;
    private String currency;
    @com.fasterxml.jackson.annotation.JsonFormat(shape = com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
    private java.math.BigDecimal fte;
    @com.fasterxml.jackson.annotation.JsonFormat(pattern = "uuuu-MM-dd", lenient = com.fasterxml.jackson.annotation.OptBoolean.FALSE)
    private java.time.LocalDate involvementStartDate;
    @com.fasterxml.jackson.annotation.JsonFormat(pattern = "uuuu-MM-dd", lenient = com.fasterxml.jackson.annotation.OptBoolean.FALSE)
    private java.time.LocalDate involvementEndDate;

    public otrRowsResponse(Long id, String member, String role, String funding, Date date, String info) {
        this.id = id;
        otrTeamMember = member;
        otrRole = role;
        otrFunding = funding;
        otrDate = date;
        otrOtherInfo = info;
    }

    public otrRowsResponse(Long id, String member, String role, String funding, Date date, String info,
            String involvementType, java.util.List<String> roles, String roleOther, String fundingSource,
            String fundingSourceOther, String fundingReference, java.math.BigDecimal allocatedAmount,
            String currency, java.math.BigDecimal fte, java.time.LocalDate involvementStartDate,
            java.time.LocalDate involvementEndDate) {
        this(id, member, role, funding, date, info);
        this.involvementType = involvementType;
        setRoles(roles);
        this.roleOther = roleOther;
        this.fundingSource = fundingSource;
        this.fundingSourceOther = fundingSourceOther;
        this.fundingReference = fundingReference;
        this.allocatedAmount = allocatedAmount;
        this.currency = currency;
        this.fte = fte;
        this.involvementStartDate = involvementStartDate;
        this.involvementEndDate = involvementEndDate;
    }

    public java.util.List<String> getRoles() {
        return roles == null ? null : new java.util.ArrayList<>(roles);
    }

    public void setRoles(java.util.List<String> value) {
        roles = value == null ? null : new java.util.ArrayList<>(value);
    }
}
