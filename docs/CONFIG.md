# Конфигурация CNDL_chat+

## Активные файлы

| Путь | Назначение |
| --- | --- |
| `.minecraft/config/cndl-chat-plus.json` | Глобальные настройки и совместимое представление Vanilla-box. |
| `.minecraft/config/server-templates/vanilla-box.json` | Единственный источник серверных настроек. |
| `.minecraft/config/cndl-chat-plus-chat-history/<server>.json` | История для нормализованного multiplayer-адреса. |
| `.minecraft/config/cndl-chat-plus-chat-bookmarks/<server>.json` | Заметки для нормализованного multiplayer-адреса. |
| `.minecraft/config/cndl-chat-plus-themes/` | Пользовательские темы и `active.txt`. |

`server-templates/vanilla-box.json` хранит каналы, фильтры, Discord-муты, друзей,
`friendLastSeen`, политику автоприёма телепорта, команды и parser settings. Существующий
корректный файл имеет приоритет. Это единственная server-specific authority, поэтому адрес,
root config, default, binding или другой JSON не могут выбрать иную конфигурацию.

`ServerCommandSettings.vanillaBoxDefaults()` и `ParserSettings.vanillaBoxDefaults()` служат
только значениями первой инициализации из совместимого config. Bundled catalog и bundled
Vanilla-box JSON в JAR отсутствуют. После инициализации нет fallback: отсутствующий или
повреждённый файл оставляет runtime inactive.

## Темы

Темы находятся в `.minecraft/config/cndl-chat-plus-themes/`. При первом запуске туда копируются
все шесть bundled-тем: `default.json`, `vanilla.json`, `midnight.json`, `contrast.json`,
`sakura.json` и `nocturne-glass.json`; существующие пользовательские файлы не перезаписываются.
Активный идентификатор хранится в `active.txt`: для файла `my-theme.json` запишите `my-theme`.
Для выбора из UI имя файла и `meta.id` должны совпадать; идентификатор в `active.txt` содержит
только латинские буквы, цифры, `_` или `-`.

Полная schema JSON: `meta` — `id`, `name`, `author` (строки), `version` (число); `colors` —
`background`, `surface`, `surfaceSecondary`, `hover`, `pressed`, `border`, `borderFocused`,
`accent`, `accentSoft`, `text`, `textMuted`, `success`, `warning`, `danger`, `online`,
`hudSurface`, `noticeSurface`, `marriageSurface`, `marriageBorder`, `marriageAccent`,
`marriageText`, `chatBackground`, `chatTabBackground`, `chatTabBackgroundHover`,
`chatTabOutline`, `chatTabText`, `chatTabTextActive`, `chatBadge` (цветы `#RRGGBB` или
`#AARRGGBB`); `geometry` — `radiusSmall`, `radiusMedium`, `radiusLarge`, `borderWidth`,
`spacingSmall`, `spacingMedium`, `spacingLarge` (числа); `chat` — `padding`, `messageSpacing`,
`width`, `height`, `tabHeight`, `tabGap` (числа), `backgroundOpacity` (число),
`overrideBackground` (boolean).

Новая тема может быть короткой: отсутствующие ключи используют встроенную тему. Bundled-файлы
также содержат `_readme`; это игнорируемый loader-ом массив подсказок, который можно оставить в
своей теме. Пример `my-theme.json`:

```json
{
  "meta": {
    "id": "my-theme",
    "name": "Моя тема",
    "author": "Игрок",
    "version": 1
  },

  "_readme": [
    "Цвета: #RRGGBB или #AARRGGBB.",
    "Пропущенные ключи используют встроенную тему."
  ],

  "colors": {
    "accent": "#FF55AAFF",
    "chatBackground": "#A0181B26",
    "chatTabBackground": "#A0000000",
    "chatTabBackgroundHover": "#C0404040",
    "chatTabOutline": "#FF55AAFF",
    "chatTabText": "#FFAAAAAA",
    "chatTabTextActive": "#FFFFFFFF",
    "chatBadge": "#FFFF5555"
  },

  "geometry": {
    "radiusSmall": 2
  },

	"chat": {
		"width": 0,
		"height": 0,
		"backgroundOpacity": 1.0,
    "tabHeight": 12,
    "tabGap": 2,
    "overrideBackground": true
  }
}
```

Отсутствующие или некорректные поля используют значение встроенной темы; неизвестные поля
игнорируются. Отсутствующий или повреждённый активный файл, как и некорректный `active.txt`,
включает встроенную тему без аварийного завершения клиента. `chat.overrideBackground: true`
включает цвет `colors.chatBackground` для фона строк чата. При `0 <= backgroundOpacity <= 1`
итоговая alpha равна `alpha(chatBackground) × backgroundOpacity`; RGB всегда берётся из
`chatBackground`. Поэтому темы с заменой фона задают `backgroundOpacity: 1.0` и собственную alpha
цвета. При `overrideBackground: false` сохраняется исходный vanilla-фон вместе с настройкой его
прозрачности и затуханием сообщений; это поведение встроенных тем `default` и `vanilla`.
`chat.padding` задаёт отступ текста и горизонтальные границы фона, hit-testing и выделения от
`0` до `32` px. `chat.messageSpacing` задаёт дополнительный шаг строк от `0` до `32` px и
одинаково применяется к layout, hit-testing и выделению. Значения вне диапазонов ограничиваются
ближайшей границей. Встроенные значения `padding: 4` и `messageSpacing: 1` сохраняют vanilla layout.
`geometry.borderWidth` влияет на рамки панелей, кнопок и полей ввода. `geometry.spacing*`
применяется на owo-экранах и owo-компонентах. `geometry.radius*` пока применяется только к
owo-компонентам; vanilla-отрисовка скруглений не поддерживает.
`chat.width` и `chat.height` задают размер чата в пикселях до scale — тех же единицах, что
возвращают `ChatComponent.getWidth()` и `getHeight()`. Значение `0` или меньше сохраняет
vanilla размер. Кнопка «Открыть папку» на экране тем открывает каталог тем в файловом менеджере ОС.

## Совместимое представление и automation bridge

`cndl-chat-plus.json` сохраняет глобальные переключатели чата, истории, заметок, HUD, звуков,
Chat Alerts, бинды, `customChatTabs`, `hiddenBuiltInTabs` и совместимое видимое представление
Vanilla-box. Сохранение использует atomic temporary file и move.

Глобальный список `chatTabOrder` задаёт порядок кнопок по ключам `builtin:<имя>` и `custom:<id>`.
Пустой список оставляет стандартный порядок. Скрытые вкладки сохраняют место, новые добавляются в конец.

`chatTabTextScalePercent` задаёт общий размер текста вкладок над чатом от `50` до `200` процентов.
Отсутствующее или некорректное значение означает `100`. Legacy `chatTabTextSize` со значениями
 `SMALL`, `NORMAL` или `LARGE` остаётся migration bridge и при отсутствии процента даёт 80, 100 или 120.

`clanLookupEnabled` — глобальный переключатель запросов `/clan lookup`; отсутствующее или `null`
значение означает `true` для совместимости. Он не меняет command template в fixed Vanilla-box config.

`marriageGuiEnabled`: глобальный переключатель marriage HUD и меню действий; отсутствующее или
`null` значение означает `true` для совместимости. При `false` данные брака остаются в профиле
игрока, а общие marriage-команды остаются доступны.

`chatTimestampColor`: глобальный цвет добавляемого модом префикса `[HH:mm]`, одно из 16 имён
Minecraft `ChatFormatting` (`GRAY`, `RED`, `AQUA` и т. п.). Отсутствие, `null`, неизвестное имя
или стиль вместо цвета означают `GRAY`. Выбор находится рядом с «Время сообщений» в настройках.
Применяется к новым сообщениям и истории при восстановлении; уже показанные строки не перекрашиваются.
Цвет тела сообщения и существующие серверные префиксы времени не меняются.

С 1.8.2 глобальные `clanChatSound` и `voiceChatSound` выключены по умолчанию.
`hudLayouts` хранит положение каждого блока в тысячных долях свободного места по осям
(`-1` сохраняет автоматическую привязку), масштаб 50–200% и непрозрачность 20–100%.
`pinnedDialogs` хранит закреплённые диалоги по ключу
«нормализованный адрес/ник в нижнем регистре». Эти данные остаются локально в основном JSON.
Мессенджер хранит переписку в `.minecraft/config/cndl-chat-plus-messenger/<UUID адреса>/pm-<ник>.jsonl`
открытым текстом. Все профили одного игрового каталога используют общую переписку для данного адреса.
Лимит, срок хранения и переключатели общей истории на новые ЛС не влияют.
При восстановлении общей истории мессенджер импортирует доступные ЛС для бесед без файла.
Поле `favorite` отмечает избранное, `archived` в первой активной строке — архив беседы.
В JSONL переписки и JSON заметок `deletedAt` хранит момент удаления в миллисекундах Unix.
Отсутствующее или нулевое значение означает активную запись. Старые файлы читаются без миграции.
Срок восстановления — 7 × 24 часа. Просроченные записи удаляются при подключении к этому адресу,
при открытии корзины, перед восстановлением и периодически во время игры. Пустой файл беседы
сохраняется, чтобы старые ЛС не вернулись из обычной истории. Корзина не очищает общую историю чата.
Перед заменой повреждённого файла сохраняется резервная копия `*.bak`.
Счётчики непрочитанных сообщений и черновики на диск не пишутся.

`friendHudLimit`: глобальный лимит строк online-друзей в HUD от `1` до `15`, по умолчанию `15`.
Отсутствующее или `null` значение становится `15`, значения вне диапазона ограничиваются
ближайшей границей. Лимит влияет только на строки online-друзей в HUD, а не на список друзей и
его paging в F8.

Каждый бинд содержит основную клавишу и необязательные Ctrl, Shift и Alt. Отсутствующие в старом
JSON поля модификаторов означают обычный одиночный бинд.

`customChatTabs` является глобальным списком пользовательских вкладок с полями `id`, `name`,
`sources` и необязательным `outgoingPrefix`. `sources` содержит один или несколько фиксированных
типов: `GLOBAL`, `LOCAL`, `CLAN`, `PRIVATE`, `DISCORD`, `SYSTEM`, `VOICE`. Произвольного текстового
фильтра нет. При отсутствии поля или JSON `null` создаётся одна вкладка по умолчанию: «ГС чат»,
источник `VOICE`, префикс `/gc`. Явный пустой список означает, что пользовательских вкладок нет.
Каждая корректная вкладка должна иметь хотя бы один источник. Повреждённые или не являющиеся
объектами элементы пропускаются, пустые списки источников отбрасываются, дубликаты источников
удаляются, пустому или повторному ID назначается новый ID. Legacy-вкладка с маркером `(Войс)`
однократно читается как `VOICE`; другие произвольные маркеры не исполняются. Список ограничен
32 вкладками, ID и название имеют лимит 64 символа, префикс — 128 символов.

`hiddenBuiltInTabs` является глобальным списком имён скрытых встроенных вкладок. Явный пустой
список показывает все встроенные вкладки. Некорректные, пустые и повторные имена игнорируются.
Оба поля добавляются к основному JSON, не входят в `VanillaBoxConfig`, не участвуют в migration
и не меняют fixed Vanilla-box config.

Поля `enabled`, `rules`, `periodicMessages`, legacy periodic singleton, `clanReplyPrefix` и
`privateReplyCommand` остаются inert automation bridge. CNDL_chat+ не показывает и не исполняет
автоответы или periodic automation. Nullable-коллекции, вложенные `null`, порядок, количество,
тексты и интервалы bridge не нормализуются, чтобы CNDL_toolkit мог мигрировать их без потерь.

`storageVersion` имеет nullable migration semantics: отсутствие, JSON `null` и `0` означают,
что переход ещё нужен. Значение `1` записывается только после сохранения Vanilla-box, проверки
архива и удаления перечисленных старых оригиналов. При `1` мод никогда не создаёт отсутствующий
или повреждённый `vanilla-box.json` из defaults.

## Миграция и архив

Перед cleanup мод читает основной JSON без изменения bridge, сохраняет и перечитывает
`server-templates/vanilla-box.json`, затем создаёт или проверяет фиксированный архив:

```text
.minecraft/config/cndl-chat-plus-retired-server-support-v1/
  manifest.json
  files/<relative-path>
```

Manifest содержит детерминированный отсортированный список `{path,size,sha256}` с lowercase
SHA-256. Каждый raw file копируется в `files/<relative-path>` через temporary file и atomic move,
после чего сравниваются путь, длина, digest и bytes. Уже совпадающий архив позволяет продолжить
прерванный запуск. Коллизия, source drift, symlink, special file, лишняя запись или ошибка
проверки прекращают cleanup без удаления оставшихся source-файлов.

После успешной проверки удаляются только manifest-listed originals:

| Путь | После успешной миграции |
| --- | --- |
| `server-templates.json` | Архивирован, затем удалён. |
| `server-templates/*.json`, кроме `vanilla-box.json` | Архивирован, затем удалён. |
| `cndl-chat-plus-template-imports/**` | Архивирован, затем удалён. |
| `cndl-chat-plus-retired-server-support-v1/**` | Остаётся неизменяемым. |
| `cndl-chat-plus.legacy-backup.json` | Остаётся без изменений. |
| `gasada-chat-responder.json` и другие branded sources | Остаются без удаления и перезаписи. |
| `gasada-chat-responder-template-imports/**` | Остаются без изменений и больше не копируются. |
| История и заметки | Остаются с прежней address-scoped семантикой. |

Оригиналы удаляются только после byte verification. Marker `storageVersion: 1` пишется последним,
поэтому повторный запуск проверяет тот же архив и не создаёт дубликаты. Повреждённый основной
config, архив или обязательный Vanilla-box config приводит к явной I/O ошибке и inactive runtime.

Для существующего fixed `vanilla-box.json` миграция добавляет `psKick: "pskick {player}"`
только в уже существующий объект `commands`, если поле отсутствует. Отсутствующий или `null`
`commands` не создаётся. Уже присутствующие `null`, пустое или пользовательское значение
не перезаписываются; fallback к команде по умолчанию отсутствует.

## Пользовательские данные

История записывается только для корректного multiplayer address, восстанавливается при join и
не создаётся в singleplayer. Заметки независимы от истории, тоже разделены по адресу и пишутся
атомарно после явного действия. Старые заметки автоматически не удаляются.
Созданные вручную записи используют значение `NOTE` в поле `channel` и не имеют отправителя.
Прежние закладки читаются из того же файла без миграции. Если bookmark JSON
нельзя прочитать полностью, перед следующим сохранением исходный файл переносится рядом под
именем `*.unreadable-<uuid>.bak`, поэтому его байты не перезаписываются. Повреждённый
history/bookmark JSON не завершает клиент аварийно, но соответствующий runtime list будет пустым.
История также сохраняет исходный файл в `*.unreadable-<uuid>.bak` перед заменой после ошибки чтения
или пропуска повреждённых элементов. Без успешного backup замены нет. Чтение/запись history ограничены
64 MiB; загружаются последние не более 49152 записей, строка JSON одного сообщения — не более 1 048 576 символов.
При усечении числа записей оригинал также сохраняется в backup.
После отказа записи bookmarks несохранённые изменения удерживаются отдельно по серверу до повторного
подключения к нему в том же процессе. Они не смешиваются с другим scope; после успешной записи
pending-копия удаляется. Перезапуск клиента при сохраняющейся ошибке диска теряет pending в памяти.

Глобальные Chat Alerts сопоставляют только видимые после фильтрации сообщения. Их регулярные
выражения компилируются при сохранении, а не в message hot path. Private messages, email,
reply payloads и суммы не должны попадать в логи.
`ChatAlertRule.cooldownSeconds` остаётся legacy-полем: хранится и сохраняется редактором,
но не ограничивает HUD/звук. Частота сигналов и Java regex-движок в 1.5.0 не менялись.

## Границы UI

Нет UI для создания, копирования, выбора, default, binding, resolve, catalog или import server
configurations. В настройках чата есть только редактор глобальных пользовательских вкладок и
видимости встроенных вкладок. Нет editable UI для fixed server commands или parser settings.
Фабрики Java не являются пользовательской конфигурацией и не перезаписывают существующие данные.
