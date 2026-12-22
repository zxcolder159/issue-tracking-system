package issue.tracker.system.api.controller;

import issue.tracker.system.api.dto.BulkEditIssuesRequest;
import issue.tracker.system.api.dto.BulkEditResultDto;
import issue.tracker.system.api.dto.BulkTrashIssuesRequest;
import issue.tracker.system.api.dto.ChangeStatusRequest;
import issue.tracker.system.api.dto.CreateIssueRequest;
import issue.tracker.system.api.dto.EditIssueRequest;
import issue.tracker.system.api.dto.IssueDto;
import issue.tracker.system.api.dto.MembershipDto;
import issue.tracker.system.api.dto.RestoreIssueRequest;
import issue.tracker.system.api.dto.StatusDto;
import issue.tracker.system.api.dto.UserSummaryDto;
import issue.tracker.system.api.mapper.IssueMapper;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.service.IssueService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

/**
 * REST API работы с задачами для сценариев UC-21..32.
 * Spring Security передаёт контроллеру действующего пользователя, а {@link IssueService}
 * проверяет права на операции и применяет правила проекта. Доменные ошибки преобразует
 * {@link IssueExceptionHandler}.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class IssueController {

    private final IssueService issueService;
    private final IssueMapper issueMapper;

    @GetMapping("/csrf")
    public CsrfToken csrf(CsrfToken token) {
        return token;
    }

    /**
     * Возвращает активные задачи проекта с необязательными фильтрами (UC-21..23).
     *
     * @param actor          действующий пользователь с доступом к проекту
     * @param projectId      id проекта
     * @param assigneeUserId необязательный фильтр по id пользователя-исполнителя
     * @param priority       необязательный фильтр по точному значению приоритета
     * @param type           необязательный фильтр по точному значению типа
     * @param titleLike      необязательный фильтр по подстроке названия
     * @return активные задачи проекта
     */
    @GetMapping("/projects/{projectId}/issues")
    public List<IssueDto> listIssues(@AuthenticationPrincipal(expression = "actor") User actor,
                                     @PathVariable Long projectId,
                                     @RequestParam(required = false) Long assigneeUserId,
                                     @RequestParam(required = false) String priority,
                                     @RequestParam(required = false) String type,
                                     @RequestParam(required = false) String titleLike) {
        IssueService.Filter filter = new IssueService.Filter(assigneeUserId, priority, type, titleLike);
        return issueMapper.toIssueDtos(issueService.findIssues(actor, projectId, filter));
    }

    @GetMapping("/projects/{projectId}/statuses")
    public List<StatusDto> projectStatuses(@AuthenticationPrincipal(expression = "actor") User actor,
                                          @PathVariable Long projectId) {
        return issueMapper.toStatusDtos(issueService.getProjectStatuses(actor, projectId));
    }

    /**
     * Открывает карточку активной задачи. Возвращает {@code 403}, если пользователю
     * недоступен проект, и {@code 404}, если задача отсутствует или лежит в корзине.
     *
     * @param actor действующий пользователь
     * @param issueId id задачи
     * @return поля карточки, включая текущий статус, автора и исполнителя
     */
    @GetMapping("/issues/{issueId}")
    public IssueDto openIssue(@AuthenticationPrincipal(expression = "actor") User actor, @PathVariable Long issueId) {
        return issueMapper.toIssueDto(issueService.getIssue(actor, issueId));
    }

    /**
     * Создаёт задачу в первом статусе жизненного цикла. Автором становится
     * действующий участник проекта.
     *
     * @param actor действующий пользователь, состоящий в проекте
     * @param projectId id проекта
     * @param request поля новой задачи
     * @return ответ {@code 201 Created} с карточкой задачи и её URI в заголовке {@code Location}
     */
    @PostMapping("/projects/{projectId}/issues")
    public ResponseEntity<IssueDto> createIssue(@AuthenticationPrincipal(expression = "actor") User actor,
                                                @PathVariable Long projectId,
                                                @RequestBody CreateIssueRequest request) {
        IssueDto created = issueMapper.toIssueDto(issueService.create(actor, issueMapper.toCreateCommand(projectId, request)));
        return ResponseEntity.created(ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/issues/{issueId}").buildAndExpand(created.id()).toUri()).body(created);
    }

    /**
     * Сохраняет частичное обновление задачи. Сервис проверяет сроки, участие
     * исполнителя в проекте и разрешение на переход в указанный статус.
     *
     * @param actor действующий пользователь с правом редактирования задачи
     * @param issueId id задачи
     * @param request поля, которые нужно изменить
     * @return карточка после сохранения изменений
     */
    @PatchMapping("/issues/{issueId}")
    public IssueDto saveChanges(@AuthenticationPrincipal(expression = "actor") User actor,
                                @PathVariable Long issueId, @RequestBody EditIssueRequest request) {
        return issueMapper.toIssueDto(issueService.edit(actor, issueId, issueMapper.toEditCommand(request)));
    }

    /**
     * Массово обновляет выбранные задачи проекта (UC-28). Задачи, для которых
     * переход в целевой статус запрещён, остаются без изменений и возвращаются в {@code skippedIssueIds}.
     */
    @PatchMapping("/projects/{projectId}/issues/bulk")
    public BulkEditResultDto bulkEdit(@AuthenticationPrincipal(expression = "actor") User actor,
                                      @PathVariable Long projectId,
                                      @RequestBody BulkEditIssuesRequest request) {
        IssueService.BulkEditResult result = issueService.bulkEdit(
                actor, projectId, issueMapper.toBulkEditCommand(request));
        return new BulkEditResultDto(
                issueMapper.toIssueDtos(result.updated()),
                result.skippedIssueIds(),
                result.skippedIssueIds().size());
    }

    /**
     * Переводит задачу в целевой статус по разрешённому для роли пользователя
     * двунаправленному переходу жизненного цикла (UC-29).
     *
     * @param actor   действующий пользователь с правом редактирования задачи
     * @param issueId id задачи
     * @param request тело запроса с id целевого статуса
     * @return карточка задачи с обновлённым статусом
     */
    @PatchMapping("/issues/{issueId}/status")
    public IssueDto changeStatus(@AuthenticationPrincipal(expression = "actor") User actor,
                                 @PathVariable Long issueId,
                                 @RequestBody(required = false) ChangeStatusRequest request) {
        Long targetStatusId = request != null ? request.targetStatusId() : null;
        return issueMapper.toIssueDto(issueService.changeStatus(actor, issueId, targetStatusId));
    }

    /**
     * Возвращает варианты исполнителя для формы создания или редактирования задачи.
     * Для назначения клиент передаёт {@link UserSummaryDto#id() id пользователя}
     * из поля {@link MembershipDto#user() user}.
     *
     * @param actor действующий пользователь с доступом к проекту
     * @param projectId id проекта
     * @return активные участники проекта в порядке имени пользователя, затем id участия
     */
    @GetMapping("/projects/{projectId}/issues/assignees")
    public List<MembershipDto> showAssignees(@AuthenticationPrincipal(expression = "actor") User actor,
                                             @PathVariable Long projectId) {
        return issueMapper.toMembershipDtos(issueService.getAssignableMembers(actor, projectId));
    }

    /**
     * Возвращает статусы, доступные из текущего статуса задачи по разрешённым
     * для роли пользователя двунаправленным переходам.
     *
     * @param actor действующий пользователь с правом редактирования задачи
     * @param issueId id задачи
     * @return целевые статусы в порядке колонок доски, затем по id
     */
    @GetMapping("/issues/{issueId}/statuses")
    public List<StatusDto> showStatuses(@AuthenticationPrincipal(expression = "actor") User actor,
                                        @PathVariable Long issueId) {
        return issueMapper.toStatusDtos(issueService.getAllowedStatuses(actor, issueId));
    }

    /**
     * Переносит задачу в корзину, проставляя время удаления. После этого
     * карточка недоступна через {@link #openIssue(User, Long)}.
     *
     * @param actor действующий пользователь с правом редактирования задачи
     * @param issueId id задачи
     * @return карточка с заполненным полем {@code deletedAt}
     */
    @DeleteMapping("/issues/{issueId}")
    public IssueDto moveToTrash(@AuthenticationPrincipal(expression = "actor") User actor,
                                @PathVariable Long issueId) {
        return issueMapper.toIssueDto(issueService.moveToTrash(actor, issueId));
    }

    /**
     * Массово переносит выбранные задачи проекта в корзину (UC-30).
     */
    @PostMapping("/projects/{projectId}/issues/bulk/trash")
    public List<IssueDto> bulkMoveToTrash(@AuthenticationPrincipal(expression = "actor") User actor,
                                          @PathVariable Long projectId,
                                          @RequestBody BulkTrashIssuesRequest request) {
        List<Long> issueIds = request != null ? request.issueIds() : null;
        return issueMapper.toIssueDtos(issueService.bulkMoveToTrash(actor, projectId, issueIds));
    }

    /**
     * Возвращает задачи проекта в корзине (UC-31). Developer и QA видят только
     * созданные ими задачи, Project Lead и системный admin — все.
     *
     * @param actor     действующий пользователь с доступом к проекту
     * @param projectId id проекта
     * @param titleLike необязательный фильтр по подстроке названия
     * @return задачи в корзине, доступные пользователю
     */
    @GetMapping("/projects/{projectId}/issues/trash")
    public List<IssueDto> trash(@AuthenticationPrincipal(expression = "actor") User actor,
                                @PathVariable Long projectId,
                                @RequestParam(required = false) String titleLike) {
        return issueMapper.toIssueDtos(issueService.trash(actor, projectId, titleLike));
    }

    /**
     * Восстанавливает задачу из корзины обратно на доску (UC-32). Если исходный
     * статус был удалён из жизненного цикла, требуется передать запасной статус.
     *
     * @param actor   действующий пользователь с правом редактирования задачи
     * @param issueId id задачи в корзине
     * @param request необязательное тело с запасным статусом восстановления
     * @return восстановленная карточка задачи с {@code deletedAt = null}
     */
    @PostMapping("/issues/{issueId}/restore")
    public IssueDto restore(@AuthenticationPrincipal(expression = "actor") User actor,
                            @PathVariable Long issueId,
                            @RequestBody(required = false) RestoreIssueRequest request) {
        Long targetStatusId = request != null ? request.targetStatusId() : null;
        return issueMapper.toIssueDto(issueService.restore(actor, issueId, targetStatusId));
    }
}
