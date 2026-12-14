/**
 * OtrRows model class
 * Represents the database table 'otrRows' in the 'starTrack' schema.
 * Records Office for Translational Research involvement in a project.
 */

package com.star_track.star_track.starTrack.model;

import lombok.*;

import jakarta.persistence.*;
import java.util.Date;
import java.util.Set;

// Lombok annotations for reducing boilerplate code
@NoArgsConstructor    // Generates a no-argument constructor
@Data                 // Combines getter, setter, equals, hashCode, and toString methods
@Entity               // Marks this class as a JPA entity
@Getter               // Generates getter methods for all fields
@Setter               // Generates setter methods for all fields
@ToString             // Generates a toString() method
@Table(name = "otrRows", catalog = "starTrack", schema = "startrack")
/* Maps the class to the 'otrRows' table in the 'starTrack' catalog and 'startrack' schema */
public class OtrRows {

    @Id // Marks this field as the primary key
    @Column(name = "id", columnDefinition = "serial")
    /* Maps this field to the 'id' column with type 'serial' */
    @GeneratedValue(strategy = GenerationType.IDENTITY, generator = "seq_name_generated_in_db")
    @SequenceGenerator(name = "seq_name_generated_in_db", sequenceName = "seq_name_generated_in_db", allocationSize = 1)
    /* Configures a sequence generator for auto-incrementing IDs */
    // PostgreSQL assigns the identity during insertion; a new entity has no ID yet.
    private Long id;

    @Column(name = "otrTeamMember") // Maps to the 'otrTeamMember' column in the database
    private String otrTeamMember;

    @Column(name = "otrRole") // Maps to the 'otrRole' column in the database
    private String otrRole;

    @Column(name = "otrFunding") // Maps to the 'otrFunding' column in the database
    private String otrFunding;

    @Column(name = "otrDate") // Maps to the 'otrDate' column in the database
    @Temporal(TemporalType.TIMESTAMP) // Specifies that this field should be stored as a TIMESTAMP
    protected Date otrDate;

    @Column(name = "otrOtherInfo") // Maps to the 'otrOtherInfo' column in the database
    private String otrOtherInfo;

    private String involvementType;
    @Convert(converter = OtrRolesConverter.class)
    @Column(columnDefinition = "TEXT")
    private java.util.List<String> roles;
    private String roleOther;
    private String fundingSource;
    private String fundingSourceOther;
    private String fundingReference;
    @Column(precision = 19, scale = 2)
    @com.fasterxml.jackson.annotation.JsonFormat(shape = com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
    private java.math.BigDecimal allocatedAmount;
    @Column(length = 3)
    private String currency;
    @Column(precision = 3, scale = 2)
    @com.fasterxml.jackson.annotation.JsonFormat(shape = com.fasterxml.jackson.annotation.JsonFormat.Shape.STRING)
    private java.math.BigDecimal fte;
    @com.fasterxml.jackson.annotation.JsonFormat(pattern = "uuuu-MM-dd", lenient = com.fasterxml.jackson.annotation.OptBoolean.FALSE)
    private java.time.LocalDate involvementStartDate;
    @com.fasterxml.jackson.annotation.JsonFormat(pattern = "uuuu-MM-dd", lenient = com.fasterxml.jackson.annotation.OptBoolean.FALSE)
    private java.time.LocalDate involvementEndDate;

    public java.util.List<String> getRoles() {
        return roles == null ? null : new java.util.ArrayList<>(roles);
    }

    public void setRoles(java.util.List<String> value) {
        roles = value == null ? null : new java.util.ArrayList<>(value);
    }

    @ManyToMany(
            fetch = FetchType.LAZY,  // Uses lazy loading for performance optimization
            mappedBy = "otrRows", // Inverse side of the relationship defined in ProjectCreate
            targetEntity = ProjectCreate.class, // Specifies the target entity for this relationship
            cascade = CascadeType.ALL // Enables cascading of all operations (persist, merge, remove, etc.)
    )
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private Set<ProjectCreate> projectCreate; // Many-to-Many relationship with ProjectCreate entity
}
