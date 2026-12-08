package issue.tracker.system.core.repository;

import issue.tracker.system.core.model.Membership;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Участия пользователей в проектах с их ролями внутри каждого проекта.
 *
 * <p>Обычные запросы исключают удалённые участия. При возврате пользователя
 * в проект используется прежняя запись участия, на которую ссылаются issues.
 */
public interface MembershipRepository extends JpaRepository<Membership, Long> {

    @EntityGraph(attributePaths = {"user", "project"})
    Optional<Membership> findByUserIdAndProjectId(Long userId, Long projectId);

    @EntityGraph(attributePaths = {"user", "project"})
    Optional<Membership> findByIdAndProjectIdAndDeletedAtNull(Long id, Long projectId);

    /**
     * Возвращает активное участие пользователя в проекте.
     *
     * @param userId    id пользователя
     * @param projectId id проекта
     * @return участие с подгруженными user и project, пусто, когда пользователь
     *         не является активным участником проекта
     */
    @EntityGraph(attributePaths = {"user", "project"})
    Optional<Membership> findByUserIdAndProjectIdAndDeletedAtNull(Long userId, Long projectId);

    /**
     * Загружает активных участников проекта вместе с аккаунтами и проектом.
     *
     * @param projectId id проекта
     * @return участия в порядке имени пользователя, затем id участия
     */
    @EntityGraph(attributePaths = {"user", "project"})
    List<Membership> findByProjectIdAndDeletedAtNullOrderByUserNameAscIdAsc(Long projectId);
}
