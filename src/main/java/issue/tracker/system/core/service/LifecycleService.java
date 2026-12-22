package issue.tracker.system.core.service;

import issue.tracker.system.core.event.ProjectChangedEvent;
import issue.tracker.system.core.exception.NotFoundException;
import issue.tracker.system.core.exception.RuleViolationException;
import issue.tracker.system.core.model.Issue;
import issue.tracker.system.core.model.Lifecycle;
import issue.tracker.system.core.model.Project;
import issue.tracker.system.core.model.ProjectRole;
import issue.tracker.system.core.model.Status;
import issue.tracker.system.core.model.Transition;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.repository.IssueRepository;
import issue.tracker.system.core.repository.LifecycleRepository;
import issue.tracker.system.core.repository.StatusRepository;
import issue.tracker.system.core.repository.TransitionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Управление lifecycle: статусы — упорядоченные колонки доски,
 * переходы — рёбра графа workflow.
 *
 * <p>Переходы двунаправленные: одно ребро покрывает перемещения между своими
 * двумя статусами в обе стороны. Статусы удаляются через soft delete
 * (они сохраняют историю своих issues), переходы удаляются окончательно
 * вместе с касающимися их статусами.
 */
@Service
@RequiredArgsConstructor
public class LifecycleService {

    private static final List<String> DEFAULT_STATUSES = List.of("To Do", "In Progress", "In Review", "Done");

    private final LifecycleRepository lifecycleRepository;
    private final StatusRepository statusRepository;
    private final TransitionRepository transitionRepository;
    private final IssueRepository issueRepository;
    private final AccessService accessService;
    private final ApplicationEventPublisher events;

    @Transactional
    public void initialize(Project project) {
        Lifecycle lifecycle = lifecycleRepository.save(Lifecycle.builder().project(project).build());
        Status previous = null;
        for (String name : DEFAULT_STATUSES) {
            int order = previous == null ? 0 : previous.getOrder() + 1;
            Status status = saveStatus(lifecycle, name, order);
            if (previous != null) {
                saveTransition(lifecycle, previous, status, EnumSet.allOf(ProjectRole.class));
            }
            previous = status;
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Workflow getWorkflow(User actor, Long projectId) {
        Long lifecycleId = getLifecycle(actor, projectId).getId();
        return new Workflow(activeStatuses(lifecycleId), transitionRepository.findByLifecycleIdOrderByIdAsc(lifecycleId));
    }

    public record Workflow(List<Status> statuses, List<Transition> transitions) {
    }

    /**
     * Предпросмотр удаления статуса (UC-20, сценарии 2a/2b/2c).
     *
     * @param statusId         id проверяемого статуса
     * @param canDelete        можно ли удалить статус ({@code false}, если он единственный)
     * @param issueCount       количество активных issues в статусе
     * @param disconnectsGraph станут ли оставшиеся статусы несвязными после удаления
     */
    public record StatusDeletionPreview(Long statusId, boolean canDelete, int issueCount, boolean disconnectsGraph) {
    }

    /**
     * UC-20 (шаг 2, сценарии 2a/2b/2c): проверяет ограничения перед удалением статуса,
     * подсчитывает число активных issues и определяет, нарушит ли удаление связность графа lifecycle.
     */
    @Transactional(readOnly = true)
    public StatusDeletionPreview previewDeleteStatus(User actor, Long projectId, Long statusId) {
        accessService.requireLead(actor, projectId);
        Lifecycle lifecycle = requireLifecycle(projectId);
        Status status = requireStatusOfLifecycle(statusId, lifecycle.getId());
        List<Status> statuses = activeStatuses(lifecycle.getId());
        boolean canDelete = statuses.size() > 1;
        int issueCount = issueRepository.findByStatusIdAndDeletedAtNull(status.getId()).size();
        boolean disconnectsGraph = canDelete && wouldDisconnectGraph(lifecycle.getId(), statuses, status.getId());
        return new StatusDeletionPreview(status.getId(), canDelete, issueCount, disconnectsGraph);
    }

    /**
     * UC-13: возвращает lifecycle проекта со статусами и переходами.
     *
     * @param actor     действующий пользователь
     * @param projectId id проекта
     * @return lifecycle
     * @throws NotFoundException когда у проекта нет lifecycle
     */
    @Transactional(readOnly = true)
    public Lifecycle getLifecycle(User actor, Long projectId) {
        accessService.requireProjectAccess(actor, projectId);
        return requireLifecycle(projectId);
    }

    /**
     * Возвращает неудалённые статусы проекта в порядке на доске; в первый
     * попадают новые issues.
     *
     * @param actor     действующий пользователь
     * @param projectId id проекта
     * @return упорядоченные статусы, пусто, когда у lifecycle их нет
     */
    @Transactional(readOnly = true)
    public List<Status> getStatuses(User actor, Long projectId) {
        return statusRepository.findByLifecycleIdAndDeletedAtNullOrderByOrderAscIdAsc(
                getLifecycle(actor, projectId).getId());
    }

    /**
     * UC-14: создаёт статус. Новый статус всегда становится последней колонкой
     * доски; опционально он связывается с указанными статусами переходами,
     * разрешёнными указанным ролям.
     *
     * @param actor            действующий пользователь, должен быть Project Lead или admin
     * @param projectId        id проекта
     * @param name             непустое название нового статуса
     * @param connectToStatusIds id статусов, с которыми создать переходы,
     *                           может быть {@code null} или пустым — тогда переходов нет
     * @param allowedRoles     роли, которым разрешено пользоваться созданными переходами,
     *                         обязательны, если указаны связанные статусы
     * @return сохранённый статус
     * @throws RuleViolationException когда название пустое
     */
    @Transactional
    public Status createStatus(User actor, Long projectId, String name,
                               Set<Long> connectToStatusIds, Set<ProjectRole> allowedRoles) {
        Lifecycle lifecycle = lockWorkflow(actor, projectId);
        String normalized = normalizeStatusName(name);
        Set<Long> targets = connectToStatusIds == null ? Set.of() : connectToStatusIds;
        if (!targets.isEmpty()) {
            validateRoles(allowedRoles);
        }
        List<Status> connected = targets.stream()
                .map(targetId -> requireStatusOfLifecycle(targetId, lifecycle.getId()))
                .toList();
        int nextOrder = activeStatuses(lifecycle.getId()).stream().mapToInt(Status::getOrder).max().orElse(-1) + 1;
        Status status = saveStatus(lifecycle, normalized, nextOrder);
        connected.forEach(target -> saveTransition(lifecycle, status, target, allowedRoles));
        publishLifecycleChanged(projectId, status.getId());
        return status;
    }

    @Transactional
    public Status renameStatus(User actor, Long projectId, Long statusId, String name) {
        Lifecycle lifecycle = lockWorkflow(actor, projectId);
        Status status = requireStatusOfLifecycle(statusId, lifecycle.getId());
        status.setName(normalizeStatusName(name));
        publishLifecycleChanged(projectId, status.getId());
        return status;
    }

    @Transactional
    public List<Status> reorderStatuses(User actor, Long projectId, List<Long> statusIds) {
        Lifecycle lifecycle = lockWorkflow(actor, projectId);
        List<Status> current = activeStatuses(lifecycle.getId());
        var statusesById = current.stream().collect(Collectors.toMap(Status::getId, status -> status));
        if (statusIds == null || statusIds.size() != current.size()
                || !new HashSet<>(statusIds).equals(statusesById.keySet())) {
            throw new RuleViolationException("Укажите каждый активный статус проекта ровно один раз");
        }
        List<Status> reordered = statusIds.stream().map(statusesById::get).toList();
        for (int index = 0; index < reordered.size(); index++) {
            reordered.get(index).setOrder(index);
        }
        publishLifecycleChanged(projectId, null);
        return reordered;
    }

    /**
     * UC-17: добавляет ребро между двумя статусами. Ребро работает в обе
     * стороны; одна и та же пара статусов может быть связана только один раз.
     *
     * @param actor         действующий пользователь, должен быть Project Lead или admin
     * @param projectId     id проекта
     * @param fromStatusId  id первого статуса
     * @param toStatusId    id второго статуса
     * @param allowedRoles  непустое множество ролей, которым разрешено перемещать issues по ребру
     * @return сохранённый переход
     * @throws RuleViolationException когда роли пусты, статусы совпадают
     *         или пара уже связана в любом из направлений
     */
    @Transactional
    public Transition addTransition(User actor, Long projectId, Long fromStatusId, Long toStatusId,
                                    Set<ProjectRole> allowedRoles) {
        lockSettings(actor, projectId);
        validateRoles(allowedRoles);
        if (fromStatusId == null || toStatusId == null) {
            throw new RuleViolationException("Укажите два статуса перехода");
        }
        if (fromStatusId.equals(toStatusId)) {
            throw new RuleViolationException("Переход статуса в самого себя не имеет смысла");
        }
        Lifecycle lifecycle = requireLifecycle(projectId);
        Status from = requireStatusOfLifecycle(fromStatusId, lifecycle.getId());
        Status to = requireStatusOfLifecycle(toStatusId, lifecycle.getId());
        if (!findEdge(lifecycle.getId(), from.getId(), to.getId()).isEmpty()) {
            throw new RuleViolationException(
                    "Переход между статусами «%s» и «%s» уже существует".formatted(from.getName(), to.getName()));
        }
        Transition created = saveTransition(lifecycle, from, to, allowedRoles);
        publishLifecycleChanged(projectId, created.getId());
        return created;
    }

    /**
     * UC-18: заменяет множество ролей, которым разрешён переход.
     *
     * @param actor         действующий пользователь, должен быть Project Lead или admin
     * @param projectId     id проекта, которому принадлежит переход
     * @param transitionId  id перехода
     * @param allowedRoles  непустое множество новых ролей
     * @return обновлённый переход
     * @throws RuleViolationException когда роли пусты
     */
    @Transactional
    public Transition updateTransitionRoles(User actor, Long projectId, Long transitionId,
                                            Set<ProjectRole> allowedRoles) {
        lockSettings(actor, projectId);
        validateRoles(allowedRoles);
        Transition transition = requireTransitionOfProject(transitionId, projectId);
        transition.setAllowRoles(new HashSet<>(allowedRoles));
        publishLifecycleChanged(projectId, transition.getId());
        return transition;
    }

    /**
     * UC-19: удаляет ребро. Issues, уже лежащие в этих двух статусах,
     * остаются ровно на месте.
     *
     * @param actor        действующий пользователь, должен быть Project Lead или admin
     * @param projectId    id проекта, которому принадлежит переход
     * @param transitionId id удаляемого перехода
     */
    @Transactional
    public void deleteTransition(User actor, Long projectId, Long transitionId) {
        lockSettings(actor, projectId);
        Transition transition = requireTransitionOfProject(transitionId, projectId);
        transitionRepository.delete(transition);
        publishLifecycleChanged(projectId, transitionId);
    }

    /**
     * UC-20: удаляет статус через soft delete вместе с его колонкой доски,
     * переносит его активные issues в выбранный целевой статус и окончательно
     * удаляет каждый переход, касающийся статуса. Когда удалена первая колонка,
     * новые issues автоматически начинают попадать в следующий статус.
     *
     * @param actor             действующий пользователь, должен быть Project Lead или admin
     * @param projectId         id проекта
     * @param statusId          id удаляемого статуса
     * @param migrationTargetId id статуса, в который перенести issues; может быть
     *                          {@code null}, только когда в статусе нет issues
     * @throws RuleViolationException когда это последний оставшийся статус
     *         lifecycle, в статусе есть issues, а цель не указана, или
     *         цель — сам удаляемый статус
     */
    @Transactional
    public void deleteStatus(User actor, Long projectId, Long statusId, Long migrationTargetId) {
        Lifecycle lifecycle = lockWorkflow(actor, projectId);
        Status status = requireStatusOfLifecycle(statusId, lifecycle.getId());
        List<Status> statuses = activeStatuses(lifecycle.getId());
        if (statuses.size() <= 1) {
            throw new RuleViolationException("Нельзя удалить единственный статус lifecycle");
        }
        List<Issue> affected = issueRepository.findByStatusIdAndDeletedAtNull(status.getId());
        if (!affected.isEmpty()) {
            if (migrationTargetId == null) {
                throw new RuleViolationException(
                        "В статусе «%s» %d issues — выберите статус для переноса"
                                .formatted(status.getName(), affected.size()));
            }
            if (migrationTargetId.equals(status.getId())) {
                throw new RuleViolationException("Нельзя переносить issues в удаляемый статус");
            }
            Status target = requireStatusOfLifecycle(migrationTargetId, lifecycle.getId());
            affected.forEach(issue -> issue.setStatus(target));
        }
        transitionRepository.deleteByFromId(status.getId());
        transitionRepository.deleteByToId(status.getId());
        status.setDeletedAt(Instant.now());
        publishLifecycleChanged(projectId, status.getId());
    }

    private boolean wouldDisconnectGraph(Long lifecycleId, List<Status> activeStatuses, Long removedStatusId) {
        Set<Long> remaining = activeStatuses.stream()
                .map(Status::getId)
                .filter(id -> !id.equals(removedStatusId))
                .collect(Collectors.toSet());
        if (remaining.size() <= 1) {
            return false;
        }
        Map<Long, Set<Long>> adjacency = new HashMap<>();
        remaining.forEach(id -> adjacency.put(id, new HashSet<>()));
        for (Transition transition : transitionRepository.findByLifecycleIdOrderByIdAsc(lifecycleId)) {
            Long fromId = transition.getFrom().getId();
            Long toId = transition.getTo().getId();
            if (remaining.contains(fromId) && remaining.contains(toId)) {
                adjacency.get(fromId).add(toId);
                adjacency.get(toId).add(fromId);
            }
        }
        Set<Long> visited = new HashSet<>();
        Queue<Long> queue = new ArrayDeque<>();
        Long start = remaining.iterator().next();
        visited.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            for (Long neighbor : adjacency.get(current)) {
                if (visited.add(neighbor)) {
                    queue.add(neighbor);
                }
            }
        }
        return visited.size() < remaining.size();
    }

    private void publishLifecycleChanged(Long projectId, Long entityId) {
        events.publishEvent(ProjectChangedEvent.of(projectId, "LIFECYCLE_UPDATED", entityId, Instant.now()));
    }

    private void lockSettings(User actor, Long projectId) {
        accessService.lockProjectForSettings(projectId);
        accessService.requireLead(actor, projectId);
    }

    private Lifecycle lockWorkflow(User actor, Long projectId) {
        lockSettings(actor, projectId);
        return requireLifecycle(projectId);
    }

    private Status saveStatus(Lifecycle lifecycle, String name, int order) {
        return statusRepository.save(Status.builder()
                .name(name)
                .order(order)
                .project(lifecycle.getProject())
                .lifecycle(lifecycle)
                .build());
    }

    private Transition saveTransition(Lifecycle lifecycle, Status from, Status to, Set<ProjectRole> roles) {
        return transitionRepository.save(Transition.builder()
                .lifecycle(lifecycle)
                .from(from)
                .to(to)
                .allowRoles(new HashSet<>(roles))
                .build());
    }

    private static void validateRoles(Set<ProjectRole> roles) {
        if (roles == null || roles.isEmpty() || roles.stream().anyMatch(role -> role == null)) {
            throw new RuleViolationException("Выберите хотя бы одну роль, которой разрешён переход");
        }
    }

    private static String normalizeStatusName(String name) {
        if (name == null || name.isBlank()) {
            throw new RuleViolationException("Название статуса обязательно");
        }
        String normalized = name.strip();
        if (normalized.indexOf('\0') >= 0 || normalized.codePointCount(0, normalized.length()) > 255) {
            throw new RuleViolationException("Название статуса должно содержать не более 255 допустимых символов");
        }
        return normalized;
    }

    /**
     * Возвращает ребро между двумя статусами в обоих направлениях, пусто,
     * когда статусы не связаны.
     *
     * @param lifecycleId id lifecycle, которому принадлежат оба статуса
     * @param statusAId   id первого статуса
     * @param statusBId   id второго статуса
     * @return все рёбра, связывающие статусы в любом направлении
     */
    List<Transition> findEdge(Long lifecycleId, Long statusAId, Long statusBId) {
        List<Transition> edge = new ArrayList<>(
                transitionRepository.findByLifecycleIdAndFromIdAndToId(lifecycleId, statusAId, statusBId));
        edge.addAll(transitionRepository.findByLifecycleIdAndFromIdAndToId(lifecycleId, statusBId, statusAId));
        return edge;
    }

    private Lifecycle requireLifecycle(Long projectId) {
        return lifecycleRepository.findByProjectId(projectId)
                .orElseThrow(() -> new NotFoundException("Lifecycle проекта %d не найден".formatted(projectId)));
    }

    private List<Status> activeStatuses(Long lifecycleId) {
        return statusRepository.findByLifecycleIdAndDeletedAtNullOrderByOrderAscIdAsc(lifecycleId);
    }

    private Status requireStatusOfLifecycle(Long statusId, Long lifecycleId) {
        if (statusId == null) {
            throw new RuleViolationException("Укажите идентификатор статуса");
        }
        Status status = statusRepository.findByIdAndDeletedAtNull(statusId)
                .orElseThrow(() -> new NotFoundException("Статус %d не найден".formatted(statusId)));
        if (!status.getLifecycle().getId().equals(lifecycleId)) {
            throw new NotFoundException("Статус %d не найден в этом lifecycle".formatted(statusId));
        }
        return status;
    }

    private Transition requireTransitionOfProject(Long transitionId, Long projectId) {
        Transition transition = transitionRepository.findById(transitionId)
                .orElseThrow(() -> new NotFoundException("Переход %d не найден".formatted(transitionId)));
        if (!transition.getLifecycle().getProject().getId().equals(projectId)) {
            throw new NotFoundException("Переход %d не найден в этом проекте".formatted(transitionId));
        }
        return transition;
    }
}
