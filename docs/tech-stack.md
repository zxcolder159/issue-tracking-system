# Технологический стек

## Бэкенд

- Java 21 + Spring Boot (Web MVC, Security, Data JPA). 
- PostgreSQL. 
- Docker Compose 

## Фронтенд

- Vue 3 + TypeScript (Composition API), сборка Vite.
- Drag-n-drop: vue-draggable-plus или vuedraggable (обёртки над Sortable.js)
- UI-кит (date picker, таблицы для List view): Element Plus / Ant Design Vue / Naive UI. 

## Инфраструктура и качество

- API: REST + JSON, документация — OpenAPI (springdoc).
- Soft delete: колонка `deleted_at`. Корзина — отдельный режим выдачи удалённых записей, а не глобальный фильтр по таблице (видимость корзины уточняем у заказчика, вопрос 12).
- Тесты: JUnit 5 + Spring Boot Test + Testcontainers (интеграционные тесты на PostgreSQL); e2e на Playwright после выбора фронта.
- CI: GitHub Actions — сборка и тесты на каждый pull request.
- Качество кода: Spotless/Checkstyle на бэкенде, ESLint/Prettier на фронтенде.

## REST API управления проектами

Регистрация `POST /api/auth/register` принимает `name`, `email` и `password` и создаёт аккаунт с ролью `USER`. `POST /api/auth/login` принимает `email` и `password` и открывает сессию. `GET /api/auth/me` возвращает текущий аккаунт, `POST /api/auth/logout` завершает сессию. Перед запросами, которые меняют данные, получите `GET /api/csrf`, сохраните cookie сессии и передайте `token` в заголовке `headerName`. После входа получите новый CSRF-токен.

| Операция | Метод и путь | Данные |
|---|---|---|
| Доступные проекты | `GET /api/projects` | |
| Просмотр проекта | `GET /api/projects/{projectId}` | |
| Создание проекта | `POST /api/projects` | `name`, `description`, `leadUserId` |
| Правка проекта | `PUT /api/projects/{projectId}` | `name`, `description` |
| Удаление проекта | `DELETE /api/projects/{projectId}` | |
| Список участников | `GET /api/projects/{projectId}/members` | |
| Поиск аккаунтов для назначения Project Lead | `GET /api/users?q=...` | Имя или email |
| Поиск аккаунтов для добавления в проект | `GET /api/projects/{projectId}/member-candidates?q=...` | Имя или email |
| Добавление участника | `POST /api/projects/{projectId}/members` | `userId`, `role` |
| Смена роли участника | `PUT /api/projects/{projectId}/members/{membershipId}` | `role` |
| Исключение участника | `DELETE /api/projects/{projectId}/members/{membershipId}` | |

Пути настройки статусов и переходов начинаются с `/api/projects/{projectId}`.

| Операция | Метод и путь | Данные |
|---|---|---|
| Чтение графа | `GET /lifecycle` | |
| Создание статуса | `POST /statuses` | `name`, при создании связей `connectToStatusIds` и `allowedRoles` |
| Переименование статуса | `PUT /statuses/{statusId}` | `name` |
| Изменение порядка колонок | `PUT /statuses/order` | `statusIds` со всеми активными статусами в новом порядке |
| Удаление статуса | `DELETE /statuses/{statusId}` | `migrationTargetId` в query, если в статусе есть активные задачи |
| Создание перехода | `POST /transitions` | `fromStatusId`, `toStatusId`, `allowedRoles` |
| Смена разрешённых ролей | `PUT /transitions/{transitionId}` | `allowedRoles` |
| Удаление перехода | `DELETE /transitions/{transitionId}` | |

Глобальная роль `ADMIN` позволяет создавать и удалять проекты. Если у новой базы ещё нет администратора, оператор назначает существующему доверенному аккаунту `users.system_role = 'ADMIN'` и пользователь входит заново. Управлять настройками и участниками могут `PROJECT_LEAD` и `ADMIN`. `DEVELOPER` и `QA` могут читать настройки своего проекта. Удаление проекта закрывает доступ ко всем его задачам. При исключении участника сохраняются ссылки из задач на его участие.

Nuxt-прокси передаёт cookies пользовательской сессии. Вход и регистрация доступны на `/login` и `/register`. На `/` открывается последний выбранный доступный проект, а переключение и создание проектов доступны в меню шапки. Адрес бэкенда задаётся переменной `NUXT_BACKEND_BASE_URL`.

## Открытые технологические вопросы

- Обновление доски в реальном времени: WebSocket/SSE или polling — зависит от ответа заказчика про совместную работу (вопрос 17).
- Полнотекстовый поиск: на текущих масштабах достаточно PostgreSQL FTS, отдельный движок не закладываем.
- Хранение вложений (если войдут в скоуп): локальная файловая система или S3-совместимое хранилище.
