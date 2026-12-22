package issue.tracker.system.issue;

import issue.tracker.system.lifecycle.StatusUsage;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Issues с запросами, учитывающими soft delete: активные issues идут на доску,
 * в список и в диаграмму Ганта, issues с установленным {@code deletedAt}
 * лежат в корзине.
 */
public interface IssueRepository extends JpaRepository<Issue, Long>, StatusUsage {

    /**
     * Возвращает активные (не в корзине) issues проекта для доски, списка
     * и диаграммы Ганта. Каждый фильтр необязателен: {@code null} отключает его.
     *
     * @param projectId      id проекта
     * @param assigneeUserId id пользователя-assignee или {@code null} для любого
     * @param priority       точное значение priority или {@code null} для любого
     * @param type           точное значение type или {@code null} для любого
     * @param titleSubstring подстрока заголовка без учёта регистра или {@code null} для любого
     * @return подходящие issues, упорядоченные по due date, затем по id
     */
    @EntityGraph(attributePaths = {
            "author.user", "author.project", "authorUser", "assignee.user", "assignee.project", "project", "status.project"
    })
    @Query("""
            select i from Issue i
            left join i.assignee assignee
            left join assignee.user assigneeUser
            where i.project.id = :projectId and i.deletedAt is null
              and (:assigneeUserId is null or assigneeUser.id = :assigneeUserId)
              and (:priority is null or i.priority = :priority)
              and (:type is null or i.type = :type)
              and (:titleSubstring is null or locate(lower(cast(:titleSubstring as string)), lower(i.title)) > 0)
            order by i.dueDate asc, i.id asc
            """)
    List<Issue> findActive(@Param("projectId") Long projectId,
                           @Param("assigneeUserId") Long assigneeUserId,
                           @Param("priority") String priority,
                           @Param("type") String type,
                           @Param("titleSubstring") String titleSubstring);

    /**
     * Возвращает все issues проекта, лежащие в корзине. Фильтрацию видимости
     * по роли (Developer и QA видят только свои) выполняет слой сервисов.
     *
     * @param projectId id проекта
     * @return issues с установленным {@code deletedAt}
     */
    @EntityGraph(attributePaths = {
            "author.user", "author.project", "authorUser", "assignee.user", "assignee.project", "project", "status.project"
    })
    List<Issue> findByProjectIdAndDeletedAtNotNull(Long projectId);

    /**
     * Возвращает активные issues, которые сейчас находятся в данном статусе;
     * используется, чтобы вывести их оттуда перед удалением статуса.
     *
     * @param statusId id статуса
     * @return активные issues в статусе
     */
    @Override
    List<Issue> findByStatusIdAndDeletedAtNull(Long statusId);

    /**
     * Возвращает активную (не в корзине) issue по id с данными автора,
     * исполнителя, проекта, статуса и жизненного цикла для карточки и переходов.
     *
     * @param id id issue
     * @return issue, пусто, когда она не найдена или лежит в корзине
     */
    @EntityGraph(attributePaths = {
            "author.user", "author.project", "authorUser", "assignee.user", "assignee.project",
            "project", "status.project", "status.lifecycle"
    })
    Optional<Issue> findByIdAndDeletedAtNull(Long id);

    /**
     * Возвращает issue по id (включая находящиеся в корзине) вместе со связями
     * для проверки прав, восстановления статуса и маппинга в DTO.
     *
     * @param id id issue
     * @return issue или пустой результат
     */
    @Override
    @EntityGraph(attributePaths = {
            "author.user", "author.project", "authorUser", "assignee.user", "assignee.project",
            "project", "status.project", "status.lifecycle"
    })
    Optional<Issue> findById(Long id);

    /**
     * Окончательно удаляет из базы задачи, помещённые в корзину в момент
     * {@code cutoff} или раньше.
     *
     * @param cutoff верхняя граница {@code deletedAt} (включительно)
     * @return количество окончательно удалённых задач
     */
    @Modifying
    @Query("delete from Issue i where i.deletedAt is not null and i.deletedAt <= :cutoff")
    int deleteExpiredTrash(@Param("cutoff") Instant cutoff);
}
