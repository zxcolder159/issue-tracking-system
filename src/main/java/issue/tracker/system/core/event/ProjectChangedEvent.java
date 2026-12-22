package issue.tracker.system.core.event;

import java.time.Instant;
import java.util.List;

/**
 * Доменное событие об изменении состояния проекта (задач или lifecycle),
 * рассылаемое подписчикам доски после фиксации транзакции (UC-21, UC-27, UC-29).
 *
 * @param projectId  id проекта
 * @param type       тип изменения (например, ISSUE_CREATED, ISSUE_STATUS_CHANGED, LIFECYCLE_UPDATED)
 * @param entityIds  id затронутых сущностей
 * @param occurredAt момент события
 */
public record ProjectChangedEvent(Long projectId, String type, List<Long> entityIds, Instant occurredAt) {

    public static ProjectChangedEvent of(Long projectId, String type, Long entityId, Instant occurredAt) {
        return new ProjectChangedEvent(projectId, type, entityId == null ? List.of() : List.of(entityId), occurredAt);
    }

    public static ProjectChangedEvent ofMany(Long projectId, String type, List<Long> entityIds, Instant occurredAt) {
        return new ProjectChangedEvent(projectId, type, entityIds == null ? List.of() : List.copyOf(entityIds), occurredAt);
    }
}
