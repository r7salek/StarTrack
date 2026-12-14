package com.star_track.star_track.starTrack.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "project_draft", schema = "startrack", catalog = "starTrack")
@Getter @Setter @NoArgsConstructor
public class ProjectDraft {
    @Id private UUID id;
    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;
    @Column(nullable = false)
    private long revision;
    @Column(name = "schema_version", nullable = false)
    private int schemaVersion;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String payload;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Column(name = "published_project_id")
    private UUID publishedProjectId;
    @Column(name = "publish_operation_id")
    private UUID publishOperationId;
}
