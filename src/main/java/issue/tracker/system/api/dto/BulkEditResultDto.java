package issue.tracker.system.api.dto;

import java.util.List;

/**
 * Результат массового изменения задач (UC-28, включая сценарий 6a).
 *
 * @param updated         обновлённые задачи
 * @param skippedIssueIds id задач, которые не изменились из-за ограничений переходов статуса
 * @param skippedCount    количество неизменённых задач
 */
public record BulkEditResultDto(List<IssueDto> updated, List<Long> skippedIssueIds, int skippedCount) {
}
