package com.star_track.star_track.starTrack.repo;

import com.star_track.star_track.starTrack.model.ProjectDraft;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectDraftRepo extends JpaRepository<ProjectDraft, UUID> {
    List<ProjectDraft> findByOwnerIdAndPublishedProjectIdIsNullOrderByUpdatedAtDesc(Long ownerId);
    Optional<ProjectDraft> findByIdAndOwnerId(UUID id, Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from ProjectDraft d where d.id = :id and d.ownerId = :ownerId")
    Optional<ProjectDraft> lockOwned(@Param("id") UUID id, @Param("ownerId") Long ownerId);
}
