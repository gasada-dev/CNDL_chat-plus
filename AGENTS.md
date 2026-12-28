# AGENTS.md — CNDL_chat+

## Scope

CNDL_chat+ — client-only Fabric-мод. Реализуйте только явно запрошенное поведение.
Без отдельной задачи сохраняйте UI, config compatibility, fixed Vanilla-box runtime isolation и
существующие серверные команды.

Не добавляйте «Расширенный игнор» и «Локальные псевдонимы».

Автоответы и periodic automation с версии 0.8.0 принадлежат CNDL_toolkit. CNDL_chat+
не показывает и не исполняет их, но сохраняет legacy JSON как migration bridge.

## Быстрая навигация

- Production: `src/client/java/ru/gasada/cndlchatplus/` (один flat package).
- Tests: `src/test/java/ru/gasada/cndlchatplus/`; fixtures: `src/test/resources/fixtures/`.
- Resources: `src/client/resources/`; metadata: `src/client/resources/fabric.mod.json`.
- Composition root, Fabric events и tick order: `CndlChatPlusClient`.
- Fixed config/store/runtime: `VanillaBoxConfig`, `VanillaBoxConfigStore`, `VanillaBoxRuntime`,
  `VanillaBoxSnapshot`; reset owner: `RuntimeResetCoordinator`.
- Storage migration/archive: `VanillaBoxStorageMigration`, `RetiredServerSupportArchive`,
  `BrandPathMigration`.
- Карта feature → owner → tests: `docs/FEATURE_MAP.md`.
- Build truth: `gradle.properties`, `build.gradle`.

## Тестовая инфраструктура

- Мод поддерживает Fabric Hot Reload для Minecraft 26.3. После каждого набора изменений
  кода или ресурсов для 26.3 самостоятельно запускайте `.\hotReload.bat` из корня проекта
  без отдельной просьбы пользователя. Задача Gradle `hotReload` обновляет `build/hotreload/mc26_3/build`.
- Перед запуском отметьте конец лога `%APPDATA%\PrismLauncher\instances\gasadaNew2\minecraft\logs\latest.log`.
  После запуска дождитесь новых записей и проверьте, что `Reloaded:` перечисляет изменённые
  классы (включая миксины), а при изменении ресурсов есть `CNDL_chat+: resources reloaded`.
  Проверьте также ошибки перезагрузки. Успех Gradle сам по себе не подтверждает применение изменений.
  Если игра закрыта или подтверждение неполное, укажите в ответе, что осталось непроверенным.

- Тестовый сервер: `/home/gasada/ai/vanillabox/vnbx-dev/server` (Folia 26.2); запуск
  `java -jar folia.jar nogui`. Поднимать только для тестов и после проверки останавливать.
- Тестовые инстансы PrismLauncher: `/home/gasada/.local/share/PrismLauncher/instances/{test,test2}`
  (MC 26.2 Fabric).
- Перед ручными тестами всегда собрать свежий JAR и подставить его в `minecraft/mods` обоих
  тестовых инстансов.
- MCP-сервер minecraft-mod-mcp — fork `/home/gasada/ai/minecraft-mod-mcp` (все изменения MCP там; bridge CLI: `packages/minecraft-mod-mcp/dist/cli.js`; клиентский мод для MCP-управления: `dist/minecraft-mcp-26.2-fabric.jar`).
- Не используйте Minecraft MCP для запуска, управления или тестирования игры, если в `AGENTS.md`
  нет отдельного прямого указания применить его для конкретной задачи. Описание MCP выше не является разрешением.

Читайте только относящиеся к задаче документы:

| Задача | Документ |
|---|---|
| Event flow, runtime, reset, threading, hot path | `docs/ARCHITECTURE.md` |
| JSON, load/save, migration, compatibility | `docs/CONFIG.md` |
| Commands, placeholders, validation, privacy | `docs/SERVER_COMMANDS.md` |
| UI и ручное поведение | `docs/MANUAL_TESTS.md` |
| Version, CI, release, JAR | `docs/RELEASE.md` |

## Перед изменением

1. Проверьте worktree; не изменяйте и не откатывайте чужие правки.
2. Найдите всех production/test callers, readers и writers изменяемого кода или поля.
3. Прочитайте ближайшие tests. Перед рефакторингом убедитесь, что изменяемое поведение покрыто;
   characterization test добавляйте только для непокрытого поведения в ближайший подходящий класс.
4. Один набор изменений ограничивайте одной подсистемой или одной пользовательской задачей.
5. Для подготовки версии, CI и публикации следуйте `docs/RELEASE.md`.
6. Каждая версия обновляет `UPDATE_NOTES.md`; его краткие пункты показываются в update screen.

## Жёсткие контракты

- Без явной задачи и migration не меняйте MOD ID, config path/JSON fields, F8, fixed
  Vanilla-box ID/path, `ChatChannel` и UI behavior. F8 открывает менеджер чата; F9 принадлежит toolkit.
- Не удаляйте и не перезаписывайте inert automation bridge: `ResponderConfig.enabled/rules/periodic*`,
  `VanillaBoxConfig.responderEnabled/rules/periodicMessages`, reply prefixes и их DTO/JSON.
- Server-specific данные применяются только через текущий `VanillaBoxSnapshot` из `VanillaBoxRuntime`.
- Missing/corrupt fixed Vanilla-box config или незавершённая storage migration очищает runtime;
  никогда не активируйте Java defaults или другой скрытый fallback.
- Сохраняйте atomic temp → move и явные ошибки I/O; не сохраняйте config из render.
- UI, connection/player list, send, HUD state и sound работают на client thread. Async HTTP
  не открывает screen напрямую.
- В message/render hot paths запрещены file I/O, HTTP и повторная компиляция regex.
- Named commands и substitutions идут через `ServerCommandService`; все CNDL_chat+ sends — через
  `OutgoingChatService`. Валидируйте данные повторно непосредственно перед отправкой.
- Не логируйте private messages, email, reply payloads и amounts.
- Не подавляйте ошибки пустым `catch`; не добавляйте сторонние материалы без ясного
  происхождения и GPL-3.0-compatible лицензии.

## Стиль кода

- Отступы — табы. Один класс = один файл, flat package `ru.gasada.cndlchatplus`.
- Mixin-классы — исключение: только в `ru.gasada.cndlchatplus.mixin` (mixin config package
  не должен включать обычные классы, иначе entrypoint не загружается).
- Package-private по умолчанию; `public` только там, где нужен внешний доступ (Fabric entrypoint,
  UI, cross-feature API). Не добавляйте getters/accessors без вызовов.
- Records для DTO (`VisibilityDecision`, `PlayerLookupData` и т.п.).
- UI-строки на русском; логи без приватных данных (см. жёсткие контракты).
- Тесты JUnit 5: `ClassNameTest` зеркалит production класс; fixtures — `src/test/resources/fixtures/`.
- Проверяйте наблюдаемое поведение, границы и реальные регрессии через используемый production-путь.
  Расширяйте существующие тесты; не дублируйте сценарии и не закрепляйте private-структуру,
  точный список методов, тривиальные getters/setters или текст UI без поведенческой причины.
- `docs/FEATURE_MAP.md` — источник истины feature → owner → tests; обновляйте при смене владельца
  или указанных тестовых классов.

## Проверка

Обычные изменения:

```bash
./gradlew test
./gradlew build
git diff --check
```

Для release/CI следуйте `docs/RELEASE.md`. В результате перечислите изменённые файлы,
автоматические и ручные проверки, риски и ограничения. Не включайте unrelated formatting,
`build/`, local config/log/JAR или персональные данные.
