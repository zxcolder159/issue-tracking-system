package issue.tracker.system.api.dto;

import java.time.Instant;
import java.util.List;

/**
 * Тело запроса на массовое изменение задач в List view (UC-28).
 * Нетронутые поля передаются как {@code null} и сохраняют текущие значения каждой задачи.
 *
 * @param issueIds       список id задач проекта для обновления
 * @param title          новое название
 * @param description    новое описание
 * @param type           новый тип
 * @param priority       новый приоритет
 * @param startDate      новая дата начала
 * @param dueDate        новая дата окончания
 * @param assigneeUserId id пользователя-исполнителя из активных участников проекта
 * @param targetStatusId id целевого статуса
 * @param clearAssignee  {@code true}, чтобы снять исполнителя
 */
public record BulkEditIssuesRequest(List<Long> issueIds, String title, String description, String type,
                                    String priority, Instant startDate, Instant dueDate, Long assigneeUserId,
                                    Long targetStatusId, Boolean clearAssignee) {
}
