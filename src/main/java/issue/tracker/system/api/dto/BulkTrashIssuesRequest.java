package issue.tracker.system.api.dto;

import java.util.List;

/**
 * Тело запроса на массовое перемещение задач в корзину из List view (UC-30).
 *
 * @param issueIds список id задач проекта для перемещения в корзину
 */
public record BulkTrashIssuesRequest(List<Long> issueIds) {
}
