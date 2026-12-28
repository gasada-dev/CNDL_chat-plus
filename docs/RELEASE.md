# Выпуск CNDL_chat+

Для каждого релиза увеличивается `mod_version`; публиковать релиз с уже использованной
версией нельзя. При подготовке релиза обновляются `README.md`, `CHANGELOG.md` и
`UPDATE_NOTES.md`. Обычные commits и push веток не требуют увеличения версии или обновления
release notes. `UPDATE_NOTES.md` редактирует только пользователь, агент лишь проверяет файл.

GitHub Release создаётся автоматически workflow `.github/workflows/release.yml` при
push тега `v<mod_version>`. Workflow повторно выполняет clean test/build, проверяет
совпадение tag и `gradle.properties`, а затем прикладывает три основных JAR:
`CNDL_chat+-<version>-mc1.21.11.jar`, `CNDL_chat+-<version>-mc26.2.jar` и
`CNDL_chat+-<version>-mc26.3.jar`.
Sources JAR и обычные CI artifacts в release не попадают.

## Подготовка

1. Установить JDK 25 и проверить `git status --short`.
2. Увеличить `mod_version` в `gradle.properties`, badge/ссылки в `README.md`,
   раздел версии в `CHANGELOG.md` и краткий список текущей версии в `UPDATE_NOTES.md`.
3. Выполнить сценарии `docs/MANUAL_TESTS.md` в отдельном профиле Prism Launcher с
   backup config.
4. Убедиться, что в корне репозитория нет JAR: для Modrinth используются только
   сборки из `build/release/`.
5. Убедиться, что `UPDATE_NOTES.md` непустой, не превышает 4096 байт и содержит только
   актуальные пользовательские изменения текущей версии.

## Локальная проверка

```bash
./gradlew clean test build assembleRelease
git diff --check
```

Проверить:

- все три JAR из `build/release/` открываются как ZIP и содержат свой `fabric.mod.json`;
- JAR `mc1.21.11` требует Java 21, а JAR `mc26.2` и `mc26.3` требуют Java 25;
- JUnit отсутствует в runtimeClasspath и внутри JAR;
- старый `gasada-chat-responder.json` копируется в `cndl-chat-plus.json` и мигрирует с backup в `Vanilla-box`;
- legacy rules/periodic/reply fields сохраняются после load/save/copy и остаются inert для миграции CNDL_toolkit;
- в JAR есть шесть встроенных тем, нет серверного каталога, `vanilla-box.json` и пользовательских config/log/tmp (см. `docs/CONFIG.md`);
- при недоступности player-profile API server lookup сохраняет named fields из active template;
- tag будет иметь точное имя `v<mod_version>`.

Для версии 0.8.0 публикация CNDL_chat+ не меняет workflow: push main выполняется позже без
release/tag. Пользовательский порядок migration: CNDL_chat+ 0.8.0 запускается первым,
затем устанавливается приватный [CNDL_toolkit 0.1.0](https://github.com/gasada-dev/CNDL_toolkit/releases/tag/v0.1.0).
F8 открывает chat manager, F9 — toolkit.

## Публикация

После commit и ручной проверки убедиться, что commits с предыдущего релиза до выпускаемого
commit изменяют `UPDATE_NOTES.md` для текущей версии. Без этого публикация релиза, включая
push тега `v<mod_version>`, запрещена до обновления файла пользователем. Обычный push ветки
этой проверкой не блокируется.

```bash
git tag v<mod_version>
git push origin main
git push origin v<mod_version>
```

Подставьте фактическую версию. Release workflow использует `contents: write`,
`actions/checkout@v4`, `actions/setup-java@v4` с Java 25 и GitHub CLI
`gh release create --verify-tag --notes-file UPDATE_NOTES.md --latest`. Если tag не равен
`v<mod_version>`, один из трёх JAR отсутствует или тесты не прошли, release не создаётся.

После завершения открыть `https://github.com/gasada-dev/CNDL_chat-plus/releases/latest`
и проверить все три asset.

## Modrinth

Для каждой версии Minecraft опубликуйте отдельный стабильный релиз Fabric с номером
`mod_version`, соответствующим основным JAR из `build/release/` и обязательной зависимостью
Fabric API. В changelog скопируйте `UPDATE_NOTES.md`. Проверьте все три файла на
[странице версий](https://modrinth.com/mod/cndl_chat-plus/versions).

С 2.0.0 `UpdateChecker` выбирает самый новый опубликованный стабильный релиз Modrinth
для текущей версии Minecraft и Fabric по номеру версии и имени основного JAR.
Текст берётся из changelog. Кнопки открывают Modrinth после подтверждения,
автоматической установки нет. GitHub Release нужен только старым клиентам.
