package issue.tracker.system.core.repository;

import issue.tracker.system.core.model.Project;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    Optional<Project> findByIdAndDeletedAtNull(Long id);

    List<Project> findByDeletedAtNullOrderByNameAscIdAsc();

    @Query("""
            select m.project from Membership m
            where m.user.id = :userId and m.deletedAt is null and m.project.deletedAt is null
            order by m.project.name, m.project.id
            """)
    List<Project> findAccessibleByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Project p where p.id = :projectId and p.deletedAt is null")
    Optional<Project> lockForSettings(Long projectId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select p from Project p where p.id = :projectId and p.deletedAt is null")
    Optional<Project> lockForIssueCreation(Long projectId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("""
            select p from Project p where p.deletedAt is null
            and exists (select i.id from Issue i where i.id = :issueId and i.project = p)
            """)
    Optional<Project> lockForIssueChange(Long issueId);
}
