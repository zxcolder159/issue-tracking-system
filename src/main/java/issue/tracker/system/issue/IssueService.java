package issue.tracker.system.issue;

import issue.tracker.system.account.SystemRole;
import issue.tracker.system.account.User;
import issue.tracker.system.account.UserRepository;
import issue.tracker.system.error.ForbiddenOperationException;
import issue.tracker.system.error.NotFoundException;
import issue.tracker.system.error.RuleViolationException;
import issue.tracker.system.lifecycle.Lifecycle;
import issue.tracker.system.lifecycle.LifecycleRepository;
import issue.tracker.system.lifecycle.Status;
import issue.tracker.system.lifecycle.StatusRepository;
import issue.tracker.system.lifecycle.Transition;
import issue.tracker.system.lifecycle.TransitionRepository;
import issue.tracker.system.project.AccessService;
import issue.tracker.system.project.Membership;
import issue.tracker.system.project.MembershipRepository;
import issue.tracker.system.project.Project;
import issue.tracker.system.project.ProjectChangedEvent;
import issue.tracker.system.project.ProjectRole;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Операции с issues для доски, списка и диаграммы Ганта.
 *
 * <p>Основные правила: новая issue всегда попадает в первый статус lifecycle,
 * а её автор — участие действующего участника; смена статуса должна идти
 * по ребру перехода, разрешённому эффективной роли actor в проекте (рёбра
 * работают в обе стороны); удаление — это soft delete: issue уходит в корзину
 * и может быть восстановлена, пока её исходный статус ещё существует.
 */
@Service
@RequiredArgsConstructor
public class IssueService {

    /** Срок хранения задач в корзине до окончательного удаления. */
    public static final Duration TRASH_RETENTION = Duration.ofDays(7);

    private final IssueRepository issueRepository;
    private final LifecycleRepository lifecycleRepository;
    private final StatusRepository statusRepository;
    private final TransitionRepository transitionRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final AccessService accessService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<Status> getProjectStatuses(User actor, Long projectId) {
        accessService.requireProjectAccess(actor, projectId);
        return statusRepository.findByLifecycleIdAndDeletedAtNullOrderByOrderAscIdAsc(requireLifecycle(projectId).getId());
    }

    /**
     * UC-21, UC-22, UC-23, UC-25: возвращает активные (не в корзине) issues
     * проекта с необязательными фильтрами. Один и тот же результат идёт
     * на доску, в список и в диаграмму Ганта.
     *
     * @param actor     действующий пользователь, любой участник проекта или admin
     * @param projectId id проекта
     * @param filter    необязательные фильтры, {@code null} трактуется как «без фильтров»
     * @return подходящие issues, упорядоченные по due date, затем по id
     */
    @Transactional(readOnly = true)
    public List<Issue> findIssues(User actor, Long projectId, Filter filter) {
        accessService.requireProjectAccess(actor, projectId);
        Filter f = filter == null ? Filter.none() : filter;
        String priority = isBlank(f.priority()) ? null : f.priority().strip();
        String type = isBlank(f.type()) ? null : f.type().strip();
        String titleSubstring = isBlank(f.titleLike()) ? null : f.titleLike().strip();
        return issueRepository.findActive(projectId, f.assigneeUserId(), priority, type, titleSubstring);
    }

    /**
     * UC-24: возвращает одну активную issue со всеми её полями.
     *
     * @param actor   действующий пользователь, любой участник проекта или admin
     * @param issueId id issue
     * @return issue
     * @throws NotFoundException когда issue не существует или лежит в корзине
     */
    @Transactional(readOnly = true)
    public Issue getIssue(User actor, Long issueId) {
        Issue issue = requireActiveIssue(issueId);
        accessService.requireProjectAccess(actor, issue.getProject().getId());
        return issue;
    }

    /**
     * Возвращает активных участников проекта, которых можно назначить исполнителями
     * при создании или редактировании задачи (UC-26 и UC-27).
     *
     * @param actor действующий пользователь, участник проекта или администратор
     * @param projectId id проекта
     * @return участия в порядке имени пользователя, затем id участия
     * @throws ForbiddenOperationException если пользователю недоступен проект
     */
    @Transactional(readOnly = true)
    public List<Membership> getAssignableMembers(User actor, Long projectId) {
        accessService.requireProjectAccess(actor, projectId);
        return membershipRepository.findByProjectIdAndDeletedAtNullOrderByUserNameAscIdAsc(projectId);
    }

    /**
     * Находит целевые статусы для формы редактирования задачи (UC-27).
     * Учитывает переходы в обе стороны от текущего статуса и разрешения
     * эффективной роли пользователя в проекте.
     *
     * @param actor действующий пользователь с правом редактирования задачи
     * @param issueId id задачи
     * @return активные целевые статусы в порядке колонок доски, затем по id
     * @throws NotFoundException если задача отсутствует или лежит в корзине
     * @throws ForbiddenOperationException если пользователь не может редактировать задачу
     */
    @Transactional(readOnly = true)
    public List<Status> getAllowedStatuses(User actor, Long issueId) {
        Issue issue = requireActiveIssue(issueId);
        accessService.requireCanEditIssue(actor, issue.getProject(), issue.resolveAuthorUser());
        ProjectRole role = accessService.requireProjectRole(actor, issue.getProject().getId());
        Long statusId = issue.getStatus().getId();
        Long lifecycleId = issue.getStatus().getLifecycle().getId();
        return Stream.concat(
                        transitionRepository.findByLifecycleIdAndFromId(lifecycleId, statusId).stream(),
                        transitionRepository.findByLifecycleIdAndToId(lifecycleId, statusId).stream())
                .filter(edge -> edge.getAllowRoles().contains(role))
                .map(edge -> statusId.equals(edge.getFrom().getId()) ? edge.getTo() : edge.getFrom())
                .filter(status -> status.getDeletedAt() == null && !statusId.equals(status.getId()))
                .distinct()
                .sorted(Comparator.comparing(Status::getOrder).thenComparing(Status::getId))
                .toList();
    }

    /**
     * UC-26: создаёт issue в первом статусе lifecycle проекта; автором
     * становится действующий участник.
     *
     * @param actor   действующий пользователь, должен быть активным участником
     *                проекта (в том числе для admin: issue не может существовать
     *                без авторского участия)
     * @param command поля новой issue; title, type, priority и обе даты
     *                обязательны, assignee необязателен
     * @return сохранённая issue
     * @throws ForbiddenOperationException когда actor не активный участник
     * @throws RuleViolationException когда title, type или priority пусты,
     *         due date раньше start date, assignee не участник проекта
     *         или в lifecycle нет статусов
     */
    @Transactional
    public Issue create(User actor, CreateCommand command) {
        if (command == null || command.projectId() == null) {
            throw new RuleViolationException("Данные для создания issue и проект обязательны");
        }
        accessService.lockProjectForIssueCreation(command.projectId());
        Membership author = membershipRepository
                .findByUserIdAndProjectIdAndDeletedAtNull(actor.getId(), command.projectId())
                .orElse(null);
        Project project;
        User authorUser;
        if (author != null) {
            project = author.getProject();
            authorUser = author.getUser();
        } else if (actor.getSystemRole() == SystemRole.ADMIN) {
            project = accessService.requireProjectAccess(actor, command.projectId());
            authorUser = userRepository.findById(actor.getId())
                    .orElseThrow(() -> new NotFoundException("Пользователь не найден"));
        } else {
            throw new ForbiddenOperationException("Пользователь не состоит в этом проекте");
        }
        validateDates(command.startDate(), command.dueDate());
        if (command.title() == null || command.title().isBlank()) {
            throw new RuleViolationException("Название issue обязательно");
        }
        if (isBlank(command.type()) || isBlank(command.priority())) {
            throw new RuleViolationException("Type и Priority обязательны");
        }
        String title = normalizeShortText(command.title(), "Название");
        String type = normalizeShortText(command.type(), "Type");
        String priority = normalizeShortText(command.priority(), "Priority");
        Membership assignee = command.assigneeUserId() == null ? null
                : requireActiveMembership(command.assigneeUserId(), command.projectId());
        List<Status> statuses = statusRepository.findByLifecycleIdAndDeletedAtNullOrderByOrderAscIdAsc(
                requireLifecycle(command.projectId()).getId());
        if (statuses.isEmpty()) {
            throw new RuleViolationException("В проекте нет ни одного статуса — сначала настройте lifecycle");
        }
        Issue saved = issueRepository.save(Issue.builder()
                .title(title)
                .description(command.description())
                .type(type)
                .priority(priority)
                .startDate(command.startDate())
                .dueDate(command.dueDate())
                .author(author)
                .authorUser(authorUser)
                .assignee(assignee)
                .project(project)
                .status(statuses.getFirst())
                .build());
        publishProjectEvent(project.getId(), "ISSUE_CREATED", saved.getId());
        return saved;
    }

    /**
     * UC-27: частичное обновление issue. Поля со значением {@code null}
     * остаются без изменений; даты проверяются как комбинация старых
     * и новых значений; смена статуса должна следовать правилам перехода
     * для роли actor; флаг {@code clearAssignee} снимает текущего исполнителя.
     *
     * @param actor   действующий пользователь: Project Lead и admin могут
     *                изменять любую issue, Developer и QA — только свою
     * @param issueId id issue
     * @param command поля для изменения, {@code null} означает «оставить текущее значение»
     * @return обновлённая issue
     * @throws RuleViolationException когда передан пустой title, объединённые
     *         даты противоречивы, assignee не участник проекта, одновременно
     *         переданы {@code assigneeUserId} и {@code clearAssignee=true},
     *         либо смена статуса нарушает правила переходов
     */
    @Transactional
    public Issue edit(User actor, Long issueId, EditCommand command) {
        accessService.lockProjectForIssueChange(issueId);
        Issue issue = requireActiveIssue(issueId);
        accessService.requireCanEditIssue(actor, issue.getProject(), issue.resolveAuthorUser());
        if (command == null) {
            throw new RuleViolationException("Данные для редактирования issue обязательны");
        }
        String title = normalizeShortText(command.title(), "Название");
        if (command.title() != null && title == null) {
            throw new RuleViolationException("Название issue не может быть пустым");
        }
        String type = normalizeShortText(command.type(), "Type");
        String priority = normalizeShortText(command.priority(), "Priority");
        Instant startDate = command.startDate() != null ? command.startDate() : issue.getStartDate();
        Instant dueDate = command.dueDate() != null ? command.dueDate() : issue.getDueDate();
        validateDates(startDate, dueDate);

        boolean clearAssignee = Boolean.TRUE.equals(command.clearAssignee());
        if (clearAssignee && command.assigneeUserId() != null) {
            throw new RuleViolationException("Нельзя одновременно назначить и снять исполнителя");
        }
        Membership newAssignee = command.assigneeUserId() != null
                ? requireActiveMembership(command.assigneeUserId(), issue.getProject().getId())
                : null;
        Status targetStatus = command.targetStatusId() != null
                ? resolveTransitionTarget(actor, issue, command.targetStatusId())
                : null;

        if (title != null) {
            issue.setTitle(title);
        }
        if (command.description() != null) {
            issue.setDescription(command.description());
        }
        if (type != null) {
            issue.setType(type);
        }
        if (priority != null) {
            issue.setPriority(priority);
        }
        issue.setStartDate(startDate);
        issue.setDueDate(dueDate);
        if (clearAssignee) {
            issue.setAssignee(null);
        } else if (newAssignee != null) {
            issue.setAssignee(newAssignee);
        }
        if (targetStatus != null) {
            issue.setStatus(targetStatus);
        }
        publishProjectEvent(issue.getProject().getId(), "ISSUE_UPDATED", issue.getId());
        return issue;
    }

    /**
     * UC-28: массовое изменение выбранных issues проекта.
     * Сценарий 6a: если для части issues смена статуса запрещена правилами переходов,
     * эти issues остаются без изменений вообще, а остальные обновляются; в результате
     * возвращается список обновлённых задач и id пропущенных задач.
     */
    @Transactional
    public BulkEditResult bulkEdit(User actor, Long projectId, BulkEditCommand command) {
        if (command == null || command.issueIds() == null || command.issueIds().isEmpty()) {
            throw new RuleViolationException("Выберите хотя бы одну issue");
        }
        if (command.issueIds().stream().anyMatch(Objects::isNull)) {
            throw new RuleViolationException("Список issue содержит пустой идентификатор");
        }
        List<Long> uniqueIds = command.issueIds().stream().distinct().toList();

        accessService.lockProjectForIssueCreation(projectId);
        accessService.requireProjectAccess(actor, projectId);

        String title = normalizeShortText(command.title(), "Название");
        if (command.title() != null && title == null) {
            throw new RuleViolationException("Название issue не может быть пустым");
        }
        String type = normalizeShortText(command.type(), "Type");
        String priority = normalizeShortText(command.priority(), "Priority");
        boolean clearAssignee = Boolean.TRUE.equals(command.clearAssignee());
        if (clearAssignee && command.assigneeUserId() != null) {
            throw new RuleViolationException("Нельзя одновременно назначить и снять исполнителя");
        }
        Membership newAssignee = command.assigneeUserId() != null
                ? requireActiveMembership(command.assigneeUserId(), projectId)
                : null;
        Status requestedStatus = null;
        if (command.targetStatusId() != null) {
            Long lifecycleId = requireLifecycle(projectId).getId();
            requestedStatus = statusRepository.findByIdAndDeletedAtNull(command.targetStatusId())
                    .orElseThrow(() -> new NotFoundException("Статус %d не найден".formatted(command.targetStatusId())));
            if (!requestedStatus.getLifecycle().getId().equals(lifecycleId)) {
                throw new RuleViolationException("Целевой статус не принадлежит lifecycle этого проекта");
            }
        }

        List<Issue> targetIssues = loadEditableProjectIssues(actor, projectId, uniqueIds);
        ProjectRole role = accessService.requireProjectRole(actor, projectId);

        List<Issue> updated = new ArrayList<>();
        List<Long> skippedIds = new ArrayList<>();

        for (Issue issue : targetIssues) {
            Status targetStatus = null;
            if (requestedStatus != null) {
                Optional<Status> allowed = findAllowedTransitionTarget(role, issue, requestedStatus);
                if (allowed.isEmpty()) {
                    skippedIds.add(issue.getId());
                    continue;
                }
                targetStatus = allowed.get();
            }

            Instant startDate = command.startDate() != null ? command.startDate() : issue.getStartDate();
            Instant dueDate = command.dueDate() != null ? command.dueDate() : issue.getDueDate();
            validateDates(startDate, dueDate);

            if (title != null) {
                issue.setTitle(title);
            }
            if (command.description() != null) {
                issue.setDescription(command.description());
            }
            if (type != null) {
                issue.setType(type);
            }
            if (priority != null) {
                issue.setPriority(priority);
            }
            issue.setStartDate(startDate);
            issue.setDueDate(dueDate);
            if (clearAssignee) {
                issue.setAssignee(null);
            } else if (newAssignee != null) {
                issue.setAssignee(newAssignee);
            }
            if (targetStatus != null) {
                issue.setStatus(targetStatus);
            }
            updated.add(issue);
        }

        if (!updated.isEmpty()) {
            events.publishEvent(ProjectChangedEvent.ofMany(
                    projectId, "ISSUES_BULK_UPDATED",
                    updated.stream().map(Issue::getId).toList(), Instant.now(clock)));
        }
        return new BulkEditResult(updated, skippedIds);
    }

    /**
     * UC-29: перемещает issue в целевой статус по ребру перехода, разрешённому
     * эффективной роли actor в проекте. Рёбра работают в обе стороны,
     * поэтому перемещение может идти по ребру в любом направлении.
     *
     * @param actor          действующий пользователь: Project Lead и admin могут
     *                       перемещать любую issue, Developer и QA — только свою
     * @param issueId        id issue
     * @param targetStatusId id целевого статуса в том же lifecycle
     * @return обновлённая issue
     * @throws RuleViolationException когда {@code targetStatusId} не указан,
     *         статусы не связаны ребром или роль actor не может им пользоваться
     */
    @Transactional
    public Issue changeStatus(User actor, Long issueId, Long targetStatusId) {
        accessService.lockProjectForIssueChange(issueId);
        Issue issue = requireActiveIssue(issueId);
        accessService.requireCanEditIssue(actor, issue.getProject(), issue.resolveAuthorUser());
        if (targetStatusId == null) {
            throw new RuleViolationException("Целевой статус обязателен");
        }
        issue.setStatus(resolveTransitionTarget(actor, issue, targetStatusId));
        publishProjectEvent(issue.getProject().getId(), "ISSUE_STATUS_CHANGED", issue.getId());
        return issue;
    }

    /**
     * UC-30: soft delete — issue исчезает с доски и из списка
     * и попадает в корзину.
     *
     * @param actor   действующий пользователь: Project Lead и admin могут
     *                отправить в корзину любую issue, Developer и QA — только свою
     * @param issueId id issue
     * @return обновлённая issue с установленным {@code deletedAt}
     */
    @Transactional
    public Issue moveToTrash(User actor, Long issueId) {
        accessService.lockProjectForIssueChange(issueId);
        Issue issue = requireActiveIssue(issueId);
        accessService.requireCanEditIssue(actor, issue.getProject(), issue.resolveAuthorUser());
        issue.setDeletedAt(Instant.now(clock));
        publishProjectEvent(issue.getProject().getId(), "ISSUE_TRASHED", issue.getId());
        return issue;
    }

    /**
     * UC-30: массовое перемещение выбранных issues проекта в корзину.
     * Проверяет права на все выбранные задачи до внесения изменений.
     */
    @Transactional
    public List<Issue> bulkMoveToTrash(User actor, Long projectId, List<Long> issueIds) {
        if (issueIds == null || issueIds.isEmpty()) {
            throw new RuleViolationException("Выберите хотя бы одну issue");
        }
        if (issueIds.stream().anyMatch(Objects::isNull)) {
            throw new RuleViolationException("Список issue содержит пустой идентификатор");
        }
        List<Long> uniqueIds = issueIds.stream().distinct().toList();

        accessService.lockProjectForIssueCreation(projectId);
        accessService.requireProjectAccess(actor, projectId);
        List<Issue> targetIssues = loadEditableProjectIssues(actor, projectId, uniqueIds);

        Instant now = Instant.now(clock);
        targetIssues.forEach(issue -> issue.setDeletedAt(now));
        events.publishEvent(ProjectChangedEvent.ofMany(projectId, "ISSUES_BULK_TRASHED", uniqueIds, now));
        return targetIssues;
    }

    /**
     * UC-31: issues проекта в корзине. Developer и QA видят только созданные
     * ими issues, Project Lead и admin — все.
     *
     * @param actor     действующий пользователь, любой участник проекта или admin
     * @param projectId id проекта
     * @return issues в корзине, видимые actor
     */
    @Transactional(readOnly = true)
    public List<Issue> trash(User actor, Long projectId) {
        return trash(actor, projectId, null);
    }

    /**
     * UC-31: issues проекта в корзине с необязательным поиском по названию.
     * Developer и QA видят только созданные ими issues, Project Lead и admin — все.
     *
     * @param actor     действующий пользователь, любой участник проекта или admin
     * @param projectId id проекта
     * @param titleLike подстрока названия без учёта регистра или {@code null}
     * @return подходящие issues в корзине, упорядоченные от недавно удалённых к старым
     */
    @Transactional(readOnly = true)
    public List<Issue> trash(User actor, Long projectId, String titleLike) {
        ProjectRole role = accessService.requireProjectRole(actor, projectId);
        Instant cutoff = trashCutoff();
        String query = titleLike == null || titleLike.isBlank()
                ? null : titleLike.strip().toLowerCase(Locale.ROOT);
        return issueRepository.findByProjectIdAndDeletedAtNotNull(projectId).stream()
                .filter(issue -> issue.getDeletedAt() != null && issue.getDeletedAt().isAfter(cutoff))
                .filter(issue -> role == ProjectRole.PROJECT_LEAD
                        || (issue.resolveAuthorUser() != null
                        && issue.resolveAuthorUser().getId().equals(actor.getId())))
                .filter(issue -> query == null
                        || (issue.getTitle() != null && issue.getTitle().toLowerCase(Locale.ROOT).contains(query)))
                .sorted(Comparator.comparing(Issue::getDeletedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Issue::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /**
     * UC-32: возвращает issue из корзины обратно на доску, в её исходный
     * статус со всеми полями. Когда исходный статус удалён из lifecycle,
     * вместо него нужно передать целевой статус того же lifecycle.
     *
     * @param actor          действующий пользователь: Project Lead и admin могут
     *                       восстановить любую issue, Developer и QA — только свою
     * @param issueId        id issue в корзине
     * @param targetStatusId запасной статус на случай, когда исходного больше
     *                       нет, {@code null} оставляет исходный
     * @return восстановленная issue
     * @throws RuleViolationException когда issue не в корзине, её исходный
     *         статус удалён, а цель не указана, или цель принадлежит
     *         другому lifecycle
     */
    @Transactional
    public Issue restore(User actor, Long issueId, Long targetStatusId) {
        accessService.lockProjectForIssueChange(issueId);
        Issue issue = issueRepository.findById(issueId)
                .orElseThrow(() -> new NotFoundException("Issue %d не найдена".formatted(issueId)));
        accessService.requireCanEditIssue(actor, issue.getProject(), issue.resolveAuthorUser());
        if (issue.getDeletedAt() == null) {
            throw new RuleViolationException("Issue не находится в корзине");
        }
        if (!issue.getDeletedAt().isAfter(trashCutoff())) {
            throw new NotFoundException("Issue %d удалена окончательно по истечении 7 дней хранения в корзине"
                    .formatted(issueId));
        }
        if (issue.getStatus().getDeletedAt() != null) {
            if (targetStatusId == null) {
                throw new RuleViolationException(
                        "Исходный статус «%s» удалён из lifecycle — выберите статус для восстановления"
                                .formatted(issue.getStatus().getName()));
            }
            Status target = statusRepository.findByIdAndDeletedAtNull(targetStatusId)
                    .orElseThrow(() -> new NotFoundException("Статус %d не найден".formatted(targetStatusId)));
            if (!target.getLifecycle().getId().equals(issue.getStatus().getLifecycle().getId())) {
                throw new RuleViolationException("Статус восстановления не принадлежит lifecycle этого проекта");
            }
            issue.setStatus(target);
        }
        issue.setDeletedAt(null);
        publishProjectEvent(issue.getProject().getId(), "ISSUE_RESTORED", issue.getId());
        return issue;
    }

    /**
     * Окончательно удаляет из базы все задачи, которые лежат в корзине
     * 7 дней и дольше.
     *
     * @return количество окончательно удалённых задач
     */
    @Transactional
    public int purgeExpiredTrash() {
        return issueRepository.deleteExpiredTrash(trashCutoff());
    }

    private List<Issue> loadEditableProjectIssues(User actor, Long projectId, List<Long> issueIds) {
        List<Issue> loaded = new ArrayList<>(issueIds.size());
        for (Long issueId : issueIds) {
            Issue issue = requireActiveIssue(issueId);
            if (!issue.getProject().getId().equals(projectId)) {
                throw new NotFoundException("Issue %d не найдена в этом проекте".formatted(issueId));
            }
            accessService.requireCanEditIssue(actor, issue.getProject(), issue.resolveAuthorUser());
            loaded.add(issue);
        }
        return loaded;
    }

    private Optional<Status> findAllowedTransitionTarget(ProjectRole role, Issue issue, Status target) {
        if (target.getId().equals(issue.getStatus().getId())) {
            return Optional.of(issue.getStatus());
        }
        Status from = issue.getStatus();
        Long lifecycleId = target.getLifecycle().getId();
        List<Transition> edge = transitionRepository
                .findByLifecycleIdAndFromIdAndToId(lifecycleId, from.getId(), target.getId());
        if (edge.isEmpty()) {
            edge = transitionRepository.findByLifecycleIdAndFromIdAndToId(lifecycleId, target.getId(), from.getId());
        }
        if (edge.isEmpty() || !edge.getFirst().getAllowRoles().contains(role)) {
            return Optional.empty();
        }
        return Optional.of(target);
    }

    private void publishProjectEvent(Long projectId, String type, Long entityId) {
        events.publishEvent(ProjectChangedEvent.of(projectId, type, entityId, Instant.now(clock)));
    }

    private Instant trashCutoff() {
        return Instant.now(clock).minus(TRASH_RETENTION);
    }

    private Status resolveTransitionTarget(User actor, Issue issue, Long targetStatusId) {
        if (targetStatusId.equals(issue.getStatus().getId())) {
            return issue.getStatus();
        }
        Status from = issue.getStatus();
        Status target = statusRepository.findByIdAndDeletedAtNull(targetStatusId)
                .orElseThrow(() -> new NotFoundException("Статус %d не найден".formatted(targetStatusId)));
        if (!target.getLifecycle().getId().equals(from.getLifecycle().getId())) {
            throw new RuleViolationException("Целевой статус не принадлежит lifecycle этого проекта");
        }
        List<Transition> edge = transitionRepository
                .findByLifecycleIdAndFromIdAndToId(target.getLifecycle().getId(), from.getId(), target.getId());
        if (edge.isEmpty()) {
            edge = transitionRepository.findByLifecycleIdAndFromIdAndToId(
                    target.getLifecycle().getId(), target.getId(), from.getId());
        }
        if (edge.isEmpty()) {
            throw new RuleViolationException(
                    "Переход из «%s» в «%s» не разрешён lifecycle".formatted(from.getName(), target.getName()));
        }
        ProjectRole role = accessService.requireProjectRole(actor, issue.getProject().getId());
        if (!edge.getFirst().getAllowRoles().contains(role)) {
            throw new RuleViolationException(
                    "Роли %s не разрешён переход «%s» → «%s»"
                            .formatted(role, from.getName(), target.getName()));
        }
        return target;
    }

    private Issue requireActiveIssue(Long issueId) {
        return issueRepository.findByIdAndDeletedAtNull(issueId)
                .orElseThrow(() -> new NotFoundException("Issue %d не найдена".formatted(issueId)));
    }

    private Membership requireActiveMembership(Long userId, Long projectId) {
        return membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(userId, projectId)
                .orElseThrow(() -> new RuleViolationException(
                        "Пользователь %d не участник проекта — назначить его assignee нельзя".formatted(userId)));
    }

    private Lifecycle requireLifecycle(Long projectId) {
        return lifecycleRepository.findByProjectId(projectId)
                .orElseThrow(() -> new NotFoundException("Lifecycle проекта %d не найден".formatted(projectId)));
    }

    private void validateDates(Instant startDate, Instant dueDate) {
        if (startDate == null || dueDate == null) {
            throw new RuleViolationException("Start date и Due date обязательны");
        }
        if (dueDate.isBefore(startDate)) {
            throw new RuleViolationException("Дата окончания не может быть раньше даты начала");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalizeShortText(String value, String fieldName) {
        if (isBlank(value)) {
            return null;
        }
        String normalized = value.strip();
        if (normalized.codePointCount(0, normalized.length()) > Issue.SHORT_TEXT_LIMIT) {
            throw new RuleViolationException("Поле «%s» должно содержать не более %d символов"
                    .formatted(fieldName, Issue.SHORT_TEXT_LIMIT));
        }
        return normalized;
    }

    /**
     * Необязательные фильтры для доски, списка и диаграммы Ганта (UC-22).
     *
     * @param assigneeUserId фильтр по id пользователя-assignee
     * @param priority       фильтр по точному значению priority
     * @param type           фильтр по точному значению type
     * @param titleLike      подстрока заголовка без учёта регистра
     */
    public record Filter(Long assigneeUserId, String priority, String type, String titleLike) {

        /**
         * Фильтр, которому подходит всё.
         *
         * @return фильтр со всеми полями {@code null}
         */
        public static Filter none() {
            return new Filter(null, null, null, null);
        }
    }

    /**
     * Поля новой issue (UC-26).
     *
     * @param projectId      проект, в котором создаётся issue
     * @param title          обязательный заголовок
     * @param description    необязательное описание в свободной форме
     * @param type           обязательное значение type
     * @param priority       обязательное значение priority
     * @param startDate      обязательное начало рабочего окна
     * @param dueDate        обязательный конец рабочего окна, не раньше начала
     * @param assigneeUserId необязательный assignee, должен быть активным участником проекта
     */
    public record CreateCommand(Long projectId, String title, String description, String type,
                                String priority, Instant startDate, Instant dueDate, Long assigneeUserId) {
    }

    /**
     * Частичное обновление issue (UC-27). Каждое поле применяется, только если
     * оно не {@code null}; нетронутые поля сохраняют текущие значения.
     *
     * @param title          новый заголовок
     * @param description    новое описание
     * @param type           новое значение type
     * @param priority       новое значение priority
     * @param startDate      новая дата начала
     * @param dueDate        новая дата окончания
     * @param assigneeUserId новый assignee, активный участник проекта
     * @param targetStatusId новый статус, должен быть достижим по разрешённому переходу
     * @param clearAssignee  {@code true}, чтобы снять текущего исполнителя
     */
    public record EditCommand(String title, String description, String type, String priority,
                              Instant startDate, Instant dueDate, Long assigneeUserId,
                              Long targetStatusId, Boolean clearAssignee) {
    }

    /**
     * Команда массового изменения issues (UC-28).
     */
    public record BulkEditCommand(List<Long> issueIds, String title, String description, String type,
                                  String priority, Instant startDate, Instant dueDate, Long assigneeUserId,
                                  Long targetStatusId, Boolean clearAssignee) {
    }

    /**
     * Результат массового изменения issues (UC-28, включая сценарий 6a).
     */
    public record BulkEditResult(List<Issue> updated, List<Long> skippedIssueIds) {
    }
}
