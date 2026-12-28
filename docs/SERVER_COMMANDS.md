# Серверные команды и исходящие сообщения

`OutgoingChatService.MinecraftTransport` является единственной точкой вызова Minecraft
`sendChat` и `sendCommand`. Перед постановкой и непосредственно перед отправкой сервис
проверяет multiplayer gate, connection, ограничения ввода и текущую runtime generation.
Команда передаётся API без начального `/`.

## Команды Vanilla-box

| Пользовательский вид | Метод | Placeholders |
| --- | --- | --- |
| `/ignoreplayer <player>` | `ServerCommandService.ignorePlayer` | `{player}` |
| `/clan lookup <player>` | `ServerCommandService.lookupFriend` | `{player}` |
| `/w <player> <message>` | `ServerCommandService.privateMessage` | `{player}`, `{message}` |
| `/pay <player> <amount>` | `ServerCommandService.pay` | `{player}`, `{amount}` |
| `/call <player>` | `ServerCommandService.call` | `{player}` |
| `/mail send <player> <message>` | `ServerCommandService.mail` | `{player}`, `{message}` |
| `/mail read`, `/mail clear` | `ServerCommandService.readMail`, `clearMail` | Только при стандартном шаблоне `mail send {player} {message}` в активном снимке. Очистка требует подтверждения в окне почты. |
| `/tpaccept` | `ServerCommandService.acceptTeleport` | Нет |
| `/tpaccept <player>` | адресный overload `ServerCommandService.acceptTeleport` для карточек/автоприёма | Ник валидируется и добавляется к существующей команде без изменения JSON template |
| `/ps add <player>` и `/ps remove <player>` | protection actions | `{player}` |
| `/pskick <player>` | дополнительное действие привата | `{player}` |
| `/vm trusted add <player>` и `/vm trusted remove <player>` | trader actions | `{player}` |
| `/claimfly` и `/enderchest` | F7 и `\` | Нет |
| `/marry kiss`, `/marry home`, `/marry tp` | marriage actions | Нет |

Строки определены `ServerCommandSettings.vanillaBoxDefaults()` только для первой инициализации
`server-templates/vanilla-box.json`. `CommandTemplateValidator` проверяет точный набор
placeholders, а `PlayerNameValidator`, `MessageValidator`, `AmountValidator` и
`InputSanitizer` повторно проверяют аргументы перед отправкой. Пустая, invalid или недоступная
команда ничего не отправляет. Fallback к bundled JSON или другой конфигурации отсутствует.

F7 и `\` являются обычными переназначаемыми key mappings и работают только при закрытом GUI,
корректном multiplayer connection и активном runtime. `Alt+ПКМ` по игроку открывает меню
Vanilla-box действий только в тех же условиях. Четыре существующие кнопки действий остаются в
меню. Диалог «Деньги» принимает сумму и отправляет `/pay <player> <amount>` только после
проверки ника и суммы. Дополнительное действие `/pskick <player>` использует тот же target и
проверки.

## Пользовательские вкладки чата

Редактируемый `outgoingPrefix` пользовательской вкладки является отдельным глобальным UI route.
Когда такая вкладка активна, текст без начального `/` отправляется как команда с её префиксом
через `OutgoingChatService` и проходит те же проверки gate, connection, длины и generation.
Например, вкладка «ГС чат» по умолчанию отправляет текст через `/gc`. Явные slash-команды
остаются vanilla command path и не получают пользовательский префикс.

Этот маршрут не открывает fixed Vanilla-box command templates, placeholders или parsers для
редактирования и не выбирает другую серверную конфигурацию.

## Отсутствующая настройка

Команды, канальные форматы и parser settings не редактируются через UI. В моде нет editor,
template import, alternate server configuration или маршрута выбора команды для другого
сервера. Placeholder templates в коде остаются внутренним форматом безопасного построения
команд, а не пользовательским механизмом выбора сервера.

## Lookup, телепорт и privacy

Friend lookup использует одну конфигурацию Vanilla-box и заранее скомпилированные parsers.
Глобальный переключатель `clanLookupEnabled` в «Расширенных настройках» отключает ручную и фоновую
очереди, а также непосредственную отправку `/clan lookup`; при отключении запрос не ставится в очередь.
`teleportRequestPattern` требует capture group 1 с валидным ником, а политика автоприёма
использует друзей из той же конфигурации. Очереди и pending results очищаются при disconnect,
invalid join и замене runtime при переходе между серверами.

CNDL_chat+ не формирует auto-reply и periodic messages. Их persisted поля остаются inert bridge
для CNDL_toolkit. Не логируйте private/mail text, reply payloads, email или суммы.
