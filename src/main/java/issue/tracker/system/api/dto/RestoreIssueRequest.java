package issue.tracker.system.api.dto;

/**
 * Тело запроса на восстановление задачи из корзины (UC-32).
 *
 * @param targetStatusId id запасного статуса того же жизненного цикла, обязателен,
 *                       если исходный статус задачи был удалён
 */
public record RestoreIssueRequest(Long targetStatusId) {
}
