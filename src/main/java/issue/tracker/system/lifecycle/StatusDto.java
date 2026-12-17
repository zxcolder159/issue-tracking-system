package issue.tracker.system.lifecycle;

import issue.tracker.system.model.Status;

/**
 * Статус жизненного цикла в карточке задачи и в списке допустимых переходов.
 *
 * @param id id статуса
 * @param name отображаемое название колонки
 * @param order позиция колонки на доске, меньшие значения идут раньше
 * @param projectId id проекта, которому принадлежит статус
 */
public record StatusDto(Long id, String name, Integer order, Long projectId) {
    public static StatusDto of(Status status) {
        if (status == null) {
            return null;
        }
        Long projectId = status.getProject() == null ? null : status.getProject().getId();
        return new StatusDto(status.getId(), status.getName(), status.getOrder(), projectId);
    }
}
