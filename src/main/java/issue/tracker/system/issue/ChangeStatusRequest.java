package issue.tracker.system.issue;

/**
 * Тело запроса на смену статуса задачи при перемещении по доске (UC-29).
 *
 * @param targetStatusId id целевого статуса в том же жизненном цикле проекта
 */
public record ChangeStatusRequest(Long targetStatusId) {
}
