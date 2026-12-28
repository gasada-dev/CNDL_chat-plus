package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class ChatHelpScreen extends CompatScreen {
	private record Tip(String action, String instruction) { }
	private record Topic(String name, String heading, Tip... tips) { }
	private record Line(int y, FormattedCharSequence text, int color) { }

	private static final List<Topic> TOPICS = List.of(
			new Topic("Управление", "Быстрые действия",
					new Tip("F8  ·  Менеджер чата", "Здесь можно добавить друга, скрыть сообщения или нажать «Настройки». Игра продолжится."),
					new Tip("Ctrl + F  ·  Поиск", "Нажмите Ctrl + F или кликните по надписи «Ctrl+F - поиск» и введите часть сообщения. Поиск работает в текущей вкладке и не учитывает регистр."),
					new Tip("ПКМ  ·  Меню сообщения", "Нажмите правой кнопкой на строку чата, чтобы скопировать текст, сохранить заметку или ответить игроку."),
					new Tip("Alt + ПКМ  ·  Меню игрока", "Подойдите к игроку, наведите на него прицел и нажмите сочетание. В меню можно управлять доступом к привату и торговцу.")),
			new Topic("Чат и заметки", "Как найти и сохранить сообщение",
					new Tip("Выбрать канал", "Откройте нужную вкладку над чатом. Число рядом с названием показывает, сколько сообщений вы пропустили."),
					new Tip("Собрать свою вкладку", "Откройте «Настройки» → «Чат» → «Настройка вкладок». Выберите, какие каналы показывать вместе."),
					new Tip("Сохранить сообщение", "Нажмите ПКМ по строке и выберите «Сохранить в заметки». Чтобы написать свою запись, откройте «Заметки» → «+ Новая заметка»."),
					new Tip("Вернуться к записям", "Откройте «Заметки» над чатом. Записи хранятся отдельно для каждого сервера, даже если история чата выключена.")),
			new Topic("Мессенджер", "Личные сообщения",
					new Tip("Открыть переписку", "Нажмите «Мессенджер» рядом с «Заметками» на любой вкладке. Число на кнопке показывает непрочитанные сообщения."),
					new Tip("Начать беседу", "Введите ник слева и нажмите «+». Напишите сообщение внизу и нажмите Enter."),
					new Tip("Избранное", "Выберите одно или несколько сообщений левой кнопкой мыши и нажмите «В избранное». Посмотреть их можно в меню «•••» → «★ Избранные»."),
					new Tip("Переслать", "Нажмите на сообщения левой кнопкой мыши, затем «Переслать». Введите ник, нажмите «Предпросмотр», проверьте текст и адресата и нажмите «Отправить»."),
					new Tip("Закрепить диалог", "Выберите собеседника и откройте «•••» → «Закрепить». Беседа появится в начале списка."),
					new Tip("Очистить переписку", "В меню «•••» выберите «Очистить». После подтверждения сообщения этой беседы исчезнут без возможности восстановления.")),
			new Topic("Друзья", "Как общаться с друзьями",
					new Tip("Добавить друга", "Во вкладке «Друзья» начните вводить ник. Tab подставит первую подсказку. Нажмите «Добавить» или «+»."),
					new Tip("Написать или перевести деньги", "Выберите друга слева. Справа появятся поля для личного сообщения, письма и перевода. Перед отправкой проверьте ник."),
					new Tip("Узнать, кто в сети", "Друзья в сети идут первыми. Чтобы видеть их во время игры, включите «HUD друзей» в разделе «На экране». Звук входа включается отдельно."),
					new Tip("Посмотреть профиль", "Откройте «Информация об игроке» вверху менеджера и введите ник. Нажмите «Обновить». В узком окне кнопка называется «Игрок».")),
			new Topic("Телепорт", "Запросы на телепорт",
					new Tip("Отправить запрос", "Откройте «Друзья», выберите игрока и нажмите «Запросить телепорт»."),
					new Tip("Принять запрос", "Откройте обычный чат и нажмите кнопку входящего запроса. Она доступна 60 секунд."),
					new Tip("Разрешить только отдельным друзьям", "Внизу справа выберите режим «Выбранные». Откройте карточку нужного друга и включите приём ТП от него."),
					new Tip("Вернуть ручное подтверждение", "Переключите автоприём на «Выкл». При автоматическом приёме кнопка и звук не появляются.")),
			new Topic("Фильтры", "Как скрыть лишнее",
					new Tip("Скрыть слово или фразу", "Откройте «Чёрный список» → «Слова и фразы». Введите текст и нажмите Enter. Звёздочка заменяет любой текст. Например, «куплю*дом» скроет и «куплю большой дом»."),
					new Tip("Скрыть игрока", "В разделе «Игроки» введите ник или выберите его из списка. «Игнор в Minecraft» отправит команду на сервер. «Скрыть в Discord» скроет сообщения из Discord только в вашем чате."),
					new Tip("Отключить весь Discord", "В настройках выключите «Чат Discord»."),
					new Tip("Что будет с историей", "Скрытые сообщения не попадают в историю и не увеличивают счётчики непрочитанных.")),
			new Topic("Настройки", "Что можно настроить",
					new Tip("Оформление", "Откройте «Настройки» → «Оформление» → «Темы», чтобы сменить оформление. Там же можно включить время сообщений и объединить повторы."),
					new Tip("Уведомления", "В разделе «Звуки» откройте «Chat Alerts» и задайте, на какие сообщения реагировать. Звуки входа друзей и запросов ТП настраиваются отдельно."),
					new Tip("Горячие клавиши", "Откройте «Бинды» и назначьте сочетания для команд. Они работают, когда игровые меню и чат закрыты."),
					new Tip("Данные Vanilla-box", "Друзья, фильтры и серверные команды относятся к конфигурации Vanilla-box. История чата разделена по адресам серверов."),
					new Tip("Обновления", "После подключения мод проверяет обновления на Modrinth. В уведомлении можно открыть страницу нужной версии или нажать «Позже».")));

	private final Screen parent;
	private final List<Line> lines = new ArrayList<>();
	private int selected;
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;
	private int contentX;
	private int scroll;
	private int maxScroll;

	ChatHelpScreen(Screen parent) {
		super(Component.literal("Справка CNDL_chat+"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		panelWidth = Math.min(570, width - 20);
		panelHeight = Math.min(310, height - 20);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		int sidebar = Math.clamp(panelWidth / 4, 94, 132);
		contentX = left + sidebar + 14;
		int step = Math.min(30, (panelHeight - 49) / TOPICS.size());
		for (int i = 0; i < TOPICS.size(); i++) {
			int index = i;
			addRenderableWidget(new StyledButton(left + 6, top + 36 + i * step, sidebar - 12, step - 2,
					Component.literal(TOPICS.get(i).name()), ignored -> select(index)) {
				@Override
				void drawButton(CompatGraphics g) {
					int x = getX(), y = getY();
					boolean activeTopic = index == selected;
					if (activeTopic || isHovered() || isFocused()) {
						g.roundedFill(x, y, x + getWidth(), y + getHeight(), safeRadiusMedium(), surfaceHover());
					}
					if (activeTopic) g.fill(x, y + 4, x + 2, y + getHeight() - 4, accent());
					g.text(font, getMessage(), x + 7, y + (getHeight() - 8) / 2, activeTopic ? accentSoft() : text());
				}
			});
		}
		addRenderableWidget(StyledButton.create(Component.literal("Назад"), ignored -> onClose())
				.bounds(left + panelWidth - 66, top + 7, 56, FIELD_HEIGHT).build());
		select(selected);
	}

	private void select(int index) {
		selected = index;
		scroll = 0;
		lines.clear();
		Topic topic = TOPICS.get(index);
		int y = wrap(topic.heading(), 0, accentSoft()) + 6;
		for (Tip tip : topic.tips()) {
			y = wrap(tip.action(), y, text()) + 2;
			y = wrap(tip.instruction(), y, textMuted()) + 10;
		}
		maxScroll = Math.max(0, y - 10 - viewportHeight());
	}

	private int wrap(String value, int y, int color) {
		for (var part : font.split(Component.literal(value), left + panelWidth - contentX - 18)) {
			lines.add(new Line(y, part, color));
			y += 11;
		}
		return y;
	}

	private int viewportHeight() {
		return panelHeight - 50;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (maxScroll == 0 || vertical == 0) return super.mouseScrolled(x, y, horizontal, vertical);
		scroll = Math.clamp(scroll - (int) Math.signum(vertical) * 33, 0, maxScroll);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
			int direction = event.key() == InputConstants.KEY_PAGEUP ? -1 : 1;
			scroll = Math.clamp(scroll + direction * (viewportHeight() - 11), 0, maxScroll);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	protected void renderBackgroundContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(graphics, width, height);
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawPanel(g, left, top, panelWidth, panelHeight);
		g.roundedFill(left + 3, top + 3, contentX - 14, top + panelHeight - 3, safeRadiusLarge(), surfacePressed());
		g.text(font, "Справка", left + 13, top + 13, text());
		g.text(font, maxScroll > 0 ? "PgUp / PgDn" : "CNDL_chat+", contentX, top + 13, textMuted());
		int start = top + 38;
		int end = start + viewportHeight();
		int rail = left + panelWidth - 9;
		g.clip(contentX, start, rail, end);
		for (Line line : lines) {
			int y = start + line.y() - scroll;
			if (y + 10 <= start || y >= end) continue;
			g.text(font, line.text(), contentX, y, line.color());
		}
		g.endClip();
		if (maxScroll > 0) {
			int thumb = viewportHeight() * viewportHeight() / (viewportHeight() + maxScroll);
			int y = start + (viewportHeight() - thumb) * scroll / maxScroll;
			g.fill(rail, start, rail + 2, end, border());
			g.fill(rail, y, rail + 2, y + thumb, accent());
		}
	}

	@Override
	public void onClose() {
		ClientUi.setScreen(minecraft, parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
