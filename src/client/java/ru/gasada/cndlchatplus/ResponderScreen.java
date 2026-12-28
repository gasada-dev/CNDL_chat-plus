package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

public final class ResponderScreen extends CompatScreen {
	private final ResponderConfig config;
	private final BlacklistTabController blacklistController;
	private final FriendsTabController friendsController;
	private final PlayerSuggestionProvider suggestionProvider = new PlayerSuggestionProvider();
	private final ScreenStatus status = new ScreenStatus();
	private final List<Button> suggestionButtons = new ArrayList<>();
	private final List<Button> friendSuggestionButtons = new ArrayList<>();
	private Tab tab = Tab.FRIENDS;
	private int panelX;
	private int panelWidth;
	private boolean compactHeader;
	private EditBox nicknameBox;
	private EditBox wordBox;
	private EditBox friendNameBox;
	private EditBox friendMessageBox;
	private EditBox friendMailBox;
	private EditBox friendAmountBox;
	private String nicknameValue = "";
	private String wordValue = "";
	private String friendNameValue = "";
	private String friendMessageValue = "";
	private String friendMailValue = "";
	private String friendAmountValue = "";
	private String selectedFriend;
	private int friendPage;
	private int friendOnlineRefreshTicks;
	private Map<String, String> friendLastSeen = Map.of();
	private boolean friendLookupsQueued;
	private Set<String> onlineFriends = Set.of();
	private BlacklistMode blacklistMode = BlacklistMode.NICKS;

	public ResponderScreen(ResponderConfig config) {
		super(Component.literal("CNDL_chat+"));
		this.config = config;
		this.blacklistController = new BlacklistTabController(config);
		this.friendsController = new FriendsTabController(config);
	}

	@Override
	protected void init() {
		panelWidth = Math.min(700, width - 20);
		panelX = (width - panelWidth) / 2;
		compactHeader = panelWidth < 570;

		var layout = new FriendsLayout(panelX, panelWidth, height);
		int headerY = 10;
		int edge = panelX + panelWidth;
		int settingsWidth = 66;
		int settingsX = edge - settingsWidth - 9;
		int infoWidth = compactHeader ? 44 : 136;
		int infoX = settingsX - 4 - infoWidth;
		addRenderableWidget(StyledButton.create(Component.literal("?"), ignored ->
				ClientUi.setScreen(minecraft, new ChatHelpScreen(this)))
				.bounds(infoX - 26, headerY, 22, 20)
				.tooltip(help("Справка и горячие клавиши")).build());
		addRenderableWidget(StyledButton.create(Component.literal(compactHeader ? "Игрок" : "Информация об игроке"), ignored ->
				ClientUi.setScreen(minecraft, new PlayerProfileScreen(this)))
				.bounds(infoX, headerY, infoWidth, 20)
				.tooltip(help("Открыть профиль игрока активного сервера")).build());
		addRenderableWidget(StyledButton.create(Component.literal("Настройки").withColor(accentSoft()), ignored ->
				ClientUi.setScreen(minecraft, new ChatSettingsScreen(this, config)))
				.bounds(settingsX, headerY, settingsWidth, 20)
				.tooltip(help("Открыть настройки CNDL_chat+")).build());
		addTabButton(Tab.BLACKLIST, layout.tabX(), headerY, layout.tabWidth());
		addTabButton(Tab.FRIENDS, layout.tabX() + layout.tabWidth() + 4, headerY,
				Math.min(layout.tabWidth(), panelWidth - layout.tabWidth() - 164));

		switch (tab) {
			case BLACKLIST -> initBlacklistTab();
			case FRIENDS -> initFriendsTab();
		}
	}

	private void addTabButton(Tab target, int x, int y, int buttonWidth) {
		Button button = addRenderableWidget(StyledButton.create(Component.literal(target.title).withColor(tab == target ? accentSoft() : text()), ignored -> {
			tab = target;
			status.clear();
			rebuildContents();
		}).bounds(x, y, buttonWidth, 20).build());
		button.active = tab != target;
		button.setTooltip(help(target.help));
	}

	private void initBlacklistTab() {
		var layout = new BlacklistLayout(panelX, panelWidth, height);
		boolean players = blacklistMode == BlacklistMode.NICKS;
		int x = layout.left();
		Button nickMode = addRenderableWidget(StyledButton.create(Component.literal("Игроки")
				.withColor(players ? accentSoft() : text()), ignored -> {
			blacklistMode = BlacklistMode.NICKS;
			status.clear();
			rebuildContents();
		}).bounds(x, 46, 64, FIELD_HEIGHT).build());
		nickMode.active = !players;
		Button wordMode = addRenderableWidget(StyledButton.create(Component.literal("Слова и фразы")
				.withColor(players ? text() : accentSoft()), ignored -> {
			blacklistMode = BlacklistMode.WORDS;
			status.clear();
			rebuildContents();
		}).bounds(x + 68, 46, 102, FIELD_HEIGHT).build());
		wordMode.active = players;
		if (players) initNicknameBlacklist();
		else initWordBlacklist();
	}

	private void initNicknameBlacklist() {
		var layout = new BlacklistLayout(panelX, panelWidth, height);
		nicknameBox = new StyledEditBox(font, layout.fieldX(), layout.fieldY(), layout.fieldWidth(), FIELD_HEIGHT,
				Component.literal("Ник игрока или имя в Discord"));
		nicknameBox.setMaxLength(DiscordNameValidator.MAX_LENGTH);
		nicknameBox.setValue(nicknameValue);
		nicknameBox.setHint(Component.literal("Введите ник игрока или имя в Discord"));
		addRenderableWidget(nicknameBox);

		addRenderableWidget(StyledButton.create(Component.literal("Игнор в Minecraft"), ignored -> addMutedPlayer())
				.bounds(layout.left(), layout.actionY(), layout.column(), FIELD_HEIGHT)
				.tooltip(help("Отправить серверу команду игнора для введённого ника")).build());
		addRenderableWidget(StyledButton.create(Component.literal("Скрыть в Discord"), ignored -> addDiscordMutedPlayer())
				.bounds(layout.right(), layout.actionY(), layout.column(), FIELD_HEIGHT)
				.tooltip(help("Скрывать в игре сообщения этого пользователя из Discord")).build());

		for (int index = 0; index < Math.min(8, layout.rows(false) + 1); index++) {
			Button suggestion = new BlacklistPlayerButton(layout, index, button -> {
				nicknameValue = button.getMessage().getString();
				nicknameBox.setValue(nicknameValue);
				setFocused(nicknameBox);
			});
			suggestion.setTooltip(help("Подставить ник"));
			suggestion.visible = false;
			suggestionButtons.add(addRenderableWidget(suggestion));
		}
		var entries = new BlacklistEntries(layout, false);
		for (String name : config.discordMutedPlayers.reversed()) {
			entries.add(name, ignored -> {
				blacklistController.removeDiscord(name);
				setStatus("Снят фильтр Discord для " + name, success());
				rebuildContents();
			});
		}
		for (Button button : entries.buttons()) addRenderableWidget(button);
		nicknameBox.setResponder(value -> {
			nicknameValue = value;
			status.clear();
			refreshSuggestions(value);
		});
		refreshSuggestions(nicknameValue);
		setInitialFocus(nicknameBox);
	}

	private void initWordBlacklist() {
		var layout = new BlacklistLayout(panelX, panelWidth, height);
		int buttonWidth = 66;
		wordBox = new StyledEditBox(font, layout.fieldX(), layout.fieldY(),
				layout.fieldWidth() - buttonWidth - 5, FIELD_HEIGHT, Component.literal("Слово или фраза"));
		wordBox.setMaxLength(64);
		wordBox.setValue(wordValue);
		wordBox.setHint(Component.literal("Слово или фраза"));
		wordBox.setResponder(value -> {
			wordValue = value;
			status.clear();
		});
		addRenderableWidget(wordBox);
		addRenderableWidget(StyledButton.create(Component.literal("Добавить"), ignored -> addMutedWord())
				.bounds(layout.right() + layout.column() - buttonWidth, layout.fieldY(), buttonWidth, FIELD_HEIGHT)
				.tooltip(help("Скрывать сообщения с этим текстом · Enter")).build());

		var entries = new BlacklistEntries(layout, true);
		for (String word : config.mutedWords.reversed()) {
			entries.add(word, ignored -> {
				blacklistController.removeWord(word);
				setStatus("Фильтр удалён", success());
				rebuildContents();
			});
		}
		for (Button button : entries.buttons()) addRenderableWidget(button);
		setInitialFocus(wordBox);
	}

	private void initFriendsTab() {
		onlineFriends = currentOnlineFriends();
		friendLastSeen = Map.copyOf(activeFriendLastSeen());
		if (!friendLookupsQueued && CndlChatPlusClient.FRIEND_LOOKUP != null) {
			CndlChatPlusClient.FRIEND_LOOKUP.queueActiveFriends();
			friendLookupsQueued = true;
		}
		var layout = new FriendsLayout(panelX, panelWidth, height);
		int columnWidth = layout.column();
		int leftX = layout.left();
		int rightX = layout.right();
		int addWidth = columnWidth < 175 ? 24 : 66;

		friendNameBox = new StyledEditBox(font, leftX, layout.start(), columnWidth - addWidth - 5, FIELD_HEIGHT,
				Component.literal("Ник друга"));
		friendNameBox.setMaxLength(16);
		friendNameBox.setValue(friendNameValue);
		friendNameBox.setHint(Component.literal("Ник игрока"));
		friendNameBox.setResponder(value -> {
			friendNameValue = value;
			refreshFriendSuggestions(value);
		});
		addRenderableWidget(friendNameBox);
		addRenderableWidget(StyledButton.create(Component.literal(addWidth == 24 ? "+" : "Добавить"), ignored -> addFriend())
				.bounds(leftX + columnWidth - addWidth, layout.start(), addWidth, FIELD_HEIGHT)
				.tooltip(help("Добавить игрока в друзья")).build());

		int suggestionWidth = (columnWidth - 4) / 2;
		for (int index = 0; index < 2; index++) {
			Button suggestion = StyledButton.create(Component.empty(), button -> {
				friendNameValue = button.getMessage().getString();
				friendNameBox.setValue(friendNameValue);
			}).bounds(leftX + index * (suggestionWidth + 4), layout.start() + 25, suggestionWidth, FIELD_HEIGHT).build();
			suggestion.visible = false;
			friendSuggestionButtons.add(addRenderableWidget(suggestion));
		}

		int visibleRows = layout.rows();
		int maxPage = maxFriendPage(visibleRows);
		friendPage = Math.clamp(friendPage, 0, maxPage);
		int start = friendPage * visibleRows;
		List<String> friends = FriendListSorter.sort(activeFriends(), onlineFriends, friendLastSeen, LocalDateTime.now());
		int count = Math.min(visibleRows, friends.size() - start);
		for (int offset = 0; offset < count; offset++) {
			String friend = friends.get(start + offset);
			boolean connected = onlineFriends.contains(friend.toLowerCase(Locale.ROOT));
			String presence = FriendRowButton.presence(connected, lastSeenFor(friend));
			var row = new FriendRowButton(leftX, layout.listTop() + offset * layout.stride(),
					columnWidth, layout.stride() - 2, friend, presence, connected, friend.equalsIgnoreCase(selectedFriend), ignored -> {
				selectedFriend = friend;
				status.clear();
				rebuildContents();
			});
			row.setTooltip(help(friend + " — " + presence));
			addRenderableWidget(row);
		}
		if (selectedFriend != null) {
			String friend = selectedFriend;
			addRenderableWidget(StyledButton.create(Component.literal(layout.removeWidth() == 20 ? "×" : "Удалить"),
					ignored -> removeFriend(friend))
					.bounds(rightX + columnWidth - layout.removeWidth(), layout.start(), layout.removeWidth(), FIELD_HEIGHT)
					.tooltip(help("Удалить " + friend + " из друзей")).build());
		}

		Button previous = addRenderableWidget(StyledButton.create(Component.literal("<"), ignored -> {
			friendPage--;
			rebuildContents();
		}).bounds(leftX, layout.footer(), 24, FIELD_HEIGHT)
				.tooltip(help("Предыдущая страница списка друзей")).build());
		previous.active = friendPage > 0;
		Button next = addRenderableWidget(StyledButton.create(Component.literal(">"), ignored -> {
			friendPage++;
			rebuildContents();
		}).bounds(leftX + columnWidth - 24, layout.footer(), 24, FIELD_HEIGHT)
				.tooltip(help("Следующая страница списка друзей")).build());
		next.active = friendPage < maxPage;
		previous.visible = next.visible = maxPage > 0;
		refreshFriendSuggestions(friendNameValue);
		if (selectedFriend != null) {
			boolean narrow = columnWidth < 190;
			int actionWidth = narrow ? 54 : 78;
			friendMessageBox = new StyledEditBox(font, rightX, layout.actionY(0), columnWidth - actionWidth - 4, FIELD_HEIGHT,
					Component.literal("Личное сообщение"));
			friendMessageBox.setMaxLength(220);
			friendMessageBox.setValue(friendMessageValue);
			friendMessageBox.setHint(Component.literal(narrow ? "Текст ЛС" : "Напишите сообщение…"));
			friendMessageBox.setResponder(value -> friendMessageValue = value);
			addRenderableWidget(friendMessageBox);
			addRenderableWidget(StyledButton.create(Component.literal(narrow ? "ЛС" : "Отправить"), ignored -> sendPrivateToFriend())
					.bounds(rightX + columnWidth - actionWidth, layout.actionY(0), actionWidth, FIELD_HEIGHT)
					.tooltip(help(commandHelp("Личное сообщение", VanillaBoxSnapshot.CommandSnapshot::privateMessage)))
					.build());

			friendMailBox = new StyledEditBox(font, rightX, layout.actionY(1), columnWidth - actionWidth - 4, FIELD_HEIGHT,
					Component.literal("Сообщение на почту"));
			friendMailBox.setMaxLength(220);
			friendMailBox.setValue(friendMailValue);
			friendMailBox.setHint(Component.literal(narrow ? "Письмо" : "Текст письма…"));
			friendMailBox.setResponder(value -> friendMailValue = value);
			addRenderableWidget(friendMailBox);
			addRenderableWidget(StyledButton.create(Component.literal("Почта"), ignored -> mailFriend())
					.bounds(rightX + columnWidth - actionWidth, layout.actionY(1), actionWidth, FIELD_HEIGHT)
					.tooltip(help(commandHelp("Почта", VanillaBoxSnapshot.CommandSnapshot::mail))).build());

			friendAmountBox = new StyledEditBox(font, rightX, layout.actionY(2), columnWidth - actionWidth - 4, FIELD_HEIGHT,
					Component.literal("Сумма"));
			friendAmountBox.setMaxLength(16);
			friendAmountBox.setValue(friendAmountValue);
			friendAmountBox.setHint(Component.literal("Сумма"));
			friendAmountBox.setResponder(value -> friendAmountValue = value);
			addRenderableWidget(friendAmountBox);
			addRenderableWidget(StyledButton.create(Component.literal(narrow ? "Перевод" : "Перевести"), ignored -> payFriend())
					.bounds(rightX + columnWidth - actionWidth, layout.actionY(2), actionWidth, FIELD_HEIGHT)
					.tooltip(help(commandHelp("Перевод", VanillaBoxSnapshot.CommandSnapshot::pay))).build());

			addRenderableWidget(StyledButton.create(Component.literal(narrow ? "Запросить ТП" : "Запросить телепорт"), ignored -> callFriend())
					.bounds(rightX, layout.actionY(3), columnWidth, FIELD_HEIGHT)
					.tooltip(help(commandHelp("Телепорт", VanillaBoxSnapshot.CommandSnapshot::call))).build());

			if (config.teleportAutoAcceptMode == TeleportAutoAcceptMode.SELECTED_FRIENDS) {
				boolean enabled = config.teleportAutoAcceptFriends.stream()
						.anyMatch(friend -> friend.equalsIgnoreCase(selectedFriend));
				StyledCycleButton<Boolean> selectedToggle = StyledCycleButton.onOff(
						enabled, rightX, layout.actionY(4), columnWidth, FIELD_HEIGHT,
						Component.literal(narrow ? "Принимать ТП" : "Принимать ТП от друга"),
						(button, value) -> friendsController.setTeleportAutoAccept(selectedFriend, value));
				addRenderableWidget(selectedToggle);
				selectedToggle.setTooltip(help("Автоматически принимать запросы телепорта от выбранного друга"));
			}
		}

		StyledCycleButton<TeleportAutoAcceptMode> autoAccept = StyledCycleButton.of(
				ResponderScreen::teleportAutoAcceptLabel, config.teleportAutoAcceptMode,
				List.of(TeleportAutoAcceptMode.OFF, TeleportAutoAcceptMode.EVERYONE,
						TeleportAutoAcceptMode.FRIENDS, TeleportAutoAcceptMode.SELECTED_FRIENDS),
				rightX, layout.footer(), columnWidth, FIELD_HEIGHT,
				Component.literal(layout.spacious() ? "" : "Авто-ТП"), (button, mode) -> {
					friendsController.setTeleportAutoAcceptMode(mode);
					rebuildContents();
				});
		addRenderableWidget(autoAccept);
		autoAccept.setTooltip(help("Выбрать, от кого автоматически принимать запросы телепорта"));
	}

	private static Component teleportAutoAcceptLabel(TeleportAutoAcceptMode mode) {
		return Component.literal(switch (mode) {
			case OFF -> "Выкл";
			case EVERYONE -> "От всех";
			case FRIENDS -> "От друзей";
			case SELECTED_FRIENDS -> "Выбранные";
		});
	}

	private int maxFriendPage(int pageSize) {
		return Pagination.maxPage(activeFriends().size(), pageSize);
	}

	private void addFriend() {
		String name = friendNameBox.getValue().trim();
		PlayerNameValidator.ValidationResult validation = PlayerNameValidator.validate(name);
		if (!validation.valid()) {
			setStatus(validation.errorMessage(), danger());
			return;
		}
		if (config.friends.stream().anyMatch(value -> value.equalsIgnoreCase(name))) {
			setStatus(name + " уже находится в друзьях", warning());
			return;
		}
		friendsController.add(name);
		selectedFriend = name;
		friendNameValue = "";
		if (CndlChatPlusClient.FRIEND_LOOKUP != null) {
			CndlChatPlusClient.FRIEND_LOOKUP.queueFriends(List.of(name));
		}
		setStatus("Добавлен друг: " + name, success());
		rebuildContents();
	}

	private void removeFriend(String name) {
		friendsController.remove(name);
		if (name.equalsIgnoreCase(selectedFriend == null ? "" : selectedFriend)) {
			selectedFriend = null;
		}
		setStatus("Друг удалён: " + name, success());
		rebuildContents();
	}

	private void sendPrivateToFriend() {
		if (!checkFriendAction()) {
			return;
		}
		String message = friendMessageBox.getValue().trim();
		if (message.isEmpty()) {
			setStatus("Введите текст личного сообщения", danger());
			return;
		}
		ServerCommandService.CommandResult result = CndlChatPlusClient.FRIEND_ACTIONS
				.privateMessage(selectedFriend, message);
		if (!result.success()) {
			setStatus(result.errorMessage(), danger());
			return;
		}
		friendMessageValue = "";
		friendMessageBox.setValue("");
		setStatus("ЛС отправлено: " + selectedFriend, success());
	}

	private void payFriend() {
		if (!checkFriendAction()) {
			return;
		}
		AmountValidator.AmountValidationResult amountResult = AmountValidator.validate(friendAmountBox.getValue());
		if (!amountResult.valid()) {
			setStatus(amountResult.errorMessage(), danger());
			return;
		}
		ServerCommandService.CommandResult result = CndlChatPlusClient.FRIEND_ACTIONS
				.pay(selectedFriend, amountResult.normalizedAmount());
		if (!result.success()) {
			setStatus(result.errorMessage(), danger());
			return;
		}
		setStatus("Перевод отправлен: " + selectedFriend, success());
	}

	private void callFriend() {
		if (!checkFriendAction()) {
			return;
		}
		ServerCommandService.CommandResult result = CndlChatPlusClient.FRIEND_ACTIONS.call(selectedFriend);
		if (!result.success()) {
			setStatus(result.errorMessage(), danger());
			return;
		}
		setStatus("Запрос телепорта отправлен: " + selectedFriend, success());
	}

	private void mailFriend() {
		if (!checkFriendAction()) {
			return;
		}
		String message = friendMailBox.getValue().trim();
		if (message.isEmpty()) {
			setStatus("Введите текст сообщения на почту", danger());
			return;
		}
		ServerCommandService.CommandResult result = CndlChatPlusClient.FRIEND_ACTIONS.mail(selectedFriend, message);
		if (!result.success()) {
			setStatus(result.errorMessage(), danger());
			return;
		}
		friendMailValue = "";
		friendMailBox.setValue("");
		setStatus("Почта отправлена: " + selectedFriend, success());
	}

	private String lastSeenFor(String friend) {
		return activeFriendLastSeen().entrySet().stream()
				.filter(entry -> entry.getKey().equalsIgnoreCase(friend))
				.map(java.util.Map.Entry::getValue)
				.findFirst()
				.orElse("нет данных");
	}

	private boolean checkFriendAction() {
		if (selectedFriend == null) {
			setStatus("Сначала выберите друга из списка", danger());
			return false;
		}
		if (minecraft.getConnection() == null) {
			setStatus("Нет подключения к серверу", danger());
			return false;
		}
		return true;
	}

	private Set<String> currentOnlineFriends() {
		Set<String> result = new HashSet<>();
		if (minecraft == null || minecraft.getConnection() == null) {
			return result;
		}
		for (String friend : activeFriends()) {
			if (minecraft.getConnection().getPlayerInfoIgnoreCase(friend) != null) {
				result.add(friend.toLowerCase(Locale.ROOT));
			}
		}
		return result;
	}

	@Override
	public void tick() {
		if (tab != Tab.FRIENDS || ++friendOnlineRefreshTicks < 20) {
			return;
		}
		friendOnlineRefreshTicks = 0;
		Set<String> current = currentOnlineFriends();
		Map<String, String> currentLastSeen = activeFriendLastSeen();
		if (friendStateChanged(current, onlineFriends, currentLastSeen, friendLastSeen)) {
			onlineFriends = current;
			friendLastSeen = Map.copyOf(currentLastSeen);
			rebuildContents();
		}
	}

	static boolean friendStateChanged(Set<String> currentOnline, Set<String> previousOnline,
			Map<String, String> currentLastSeen, Map<String, String> previousLastSeen) {
		return !currentOnline.equals(previousOnline) || !currentLastSeen.equals(previousLastSeen);
	}

	private List<String> activeFriends() {
		return CndlChatPlusClient.VANILLA_BOX_RUNTIME == null
				? config.friends
				: CndlChatPlusClient.VANILLA_BOX_RUNTIME.activeSnapshot()
						.map(VanillaBoxSnapshot::friends).orElse(List.of());
	}

	private Map<String, String> activeFriendLastSeen() {
		return CndlChatPlusClient.VANILLA_BOX_RUNTIME == null
				? config.friendLastSeen
				: CndlChatPlusClient.VANILLA_BOX_RUNTIME.activeSnapshot()
						.map(VanillaBoxSnapshot::friendLastSeen).orElse(Map.of());
	}

	private void refreshSuggestions(String query) {
		if (nicknameBox == null || minecraft == null || minecraft.getConnection() == null) {
			return;
		}

		List<String> names = suggestionProvider.suggest(minecraft, query, suggestionButtons.size());

		for (int index = 0; index < suggestionButtons.size(); index++) {
			Button button = suggestionButtons.get(index);
			button.visible = index < names.size();
			button.active = button.visible;
			if (button.visible) {
				button.setMessage(Component.literal(names.get(index)));
			}
		}
	}

	private void refreshFriendSuggestions(String query) {
		if (friendNameBox == null || minecraft == null || minecraft.getConnection() == null) {
			return;
		}

		List<String> names = query.isBlank() ? List.of()
				: suggestionProvider.suggest(minecraft, query, friendSuggestionButtons.size());

		for (int index = 0; index < friendSuggestionButtons.size(); index++) {
			Button button = friendSuggestionButtons.get(index);
			button.visible = index < names.size();
			button.active = button.visible;
			if (button.visible) {
				button.setMessage(Component.literal(names.get(index)));
				button.setTooltip(help("Подставить ник " + names.get(index)));
			}
		}
	}

	private void addMutedPlayer() {
		String nickname = nicknameBox.getValue().trim();
		PlayerNameValidator.ValidationResult validation = PlayerNameValidator.validate(nickname);
		if (!validation.valid()) {
			setStatus(validation.errorMessage(), danger());
			return;
		}

		if (minecraft.getConnection() == null) {
			setStatus("Нет подключения к серверу", danger());
			return;
		}

		ServerCommandService.CommandResult result = CndlChatPlusClient.SERVER_COMMANDS.ignorePlayer(nickname);
		if (!result.success()) {
			setStatus(result.errorMessage(), danger());
			return;
		}
		setStatus("На сервер отправлен запрос игнора для " + nickname, success());
	}

	private void addDiscordMutedPlayer() {
		if (nicknameBox == null) {
			setStatus("Откройте раздел «Игроки»", danger());
			return;
		}
		String nickname = nicknameBox.getValue().trim();
		DiscordNameValidator.ValidationResult validation = DiscordNameValidator.validate(nickname);
		if (!validation.valid()) {
			setStatus(validation.errorMessage(), danger());
			return;
		}
		if (config.discordMutedPlayers.stream().anyMatch(value -> value.equalsIgnoreCase(nickname))) {
			setStatus(nickname + " уже скрыт в списке Discord", warning());
			return;
		}

		blacklistController.addDiscord(nickname);
		nicknameValue = "";
		setStatus("Скрыты сообщения из Discord от " + nickname, success());
		rebuildContents();
	}

	private void addMutedWord() {
		String word = wordBox.getValue().trim();
		if (word.isEmpty()) {
			setStatus("Введите слово или фразу", danger());
			return;
		}
		if (config.mutedWords.stream().anyMatch(value -> value.equalsIgnoreCase(word))) {
			setStatus("Такой фильтр уже есть", warning());
			return;
		}

		blacklistController.addWord(word);
		wordValue = "";
		setStatus("Фильтр добавлен", success());
		rebuildContents();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (tab == Tab.FRIENDS && friendNameBox != null && friendNameBox.isFocused()
				&& event.key() == InputConstants.KEY_TAB && !friendSuggestionButtons.isEmpty()
				&& friendSuggestionButtons.getFirst().visible) {
			friendNameValue = friendSuggestionButtons.getFirst().getMessage().getString();
			friendNameBox.setValue(friendNameValue);
			return true;
		}
		if (tab == Tab.BLACKLIST && wordBox != null && wordBox.isFocused()
				&& (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
			addMutedWord();
			return true;
		}
		if (tab == Tab.BLACKLIST && blacklistMode == BlacklistMode.NICKS
				&& nicknameBox != null && nicknameBox.isFocused()
				&& event.key() == InputConstants.KEY_TAB && !suggestionButtons.isEmpty()
				&& suggestionButtons.getFirst().visible) {
			nicknameValue = suggestionButtons.getFirst().getMessage().getString();
			nicknameBox.setValue(nicknameValue);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	protected void renderBackgroundContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(graphics, width, height);
	}

	@Override
	protected void renderContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		var layout = new FriendsLayout(panelX, panelWidth, height);
		ScreenChrome.drawPanel(graphics, panelX, 2, panelWidth, height - 6);
		if (!compactHeader) graphics.text(font, title, panelX + 12, 16, accentSoft());
		int tabX = layout.tabX() + tab.ordinal() * (layout.tabWidth() + 4);
		int tabWidth = tab == Tab.BLACKLIST ? layout.tabWidth() : Math.min(layout.tabWidth(), panelWidth - layout.tabWidth() - 164);
		graphics.fill(tabX + 6, 32, tabX + tabWidth - 6, 34, accent());
		if (tab == Tab.BLACKLIST) {
			boolean words = blacklistMode == BlacklistMode.WORDS;
			int count = words ? config.mutedWords.size() : config.discordMutedPlayers.size();
			new BlacklistLayout(panelX, panelWidth, height).draw(graphics, font, words, count,
					!suggestionButtons.isEmpty() && suggestionButtons.getFirst().visible);
		} else {
			int left = layout.left(), right = layout.right(), column = layout.column();
			int center = right + column / 2;
			int size = activeFriends().size();
			graphics.roundedFill(left - 6, layout.start() - 6, left + column + 6, layout.footer() + 24,
					safeRadiusLarge(), surfacePressed());
			if (friendSuggestionButtons.isEmpty() || !friendSuggestionButtons.getFirst().visible) {
				String label = column < 170 ? "Друзья " + size : "Друзья · " + size;
				String count = "В сети " + onlineFriends.size();
				graphics.text(font, label, left + 2, layout.start() + 31, text());
				graphics.text(font, count, left + column - font.width(count) - 2, layout.start() + 31, online());
			}
			if (size == 0) {
				graphics.centeredText(font, "Пока нет друзей", left + column / 2, layout.listTop() + 10, textMuted());
			}
			int pages = Pagination.maxPage(size, layout.rows()) + 1;
			if (pages > 1) {
				graphics.centeredText(font, (friendPage + 1) + " / " + pages, left + column / 2, layout.footer() + 6, textMuted());
			}
			if (selectedFriend == null) {
				int y = (layout.start() + layout.footer()) / 2 - 20;
				graphics.centeredText(font, size == 0 ? "Добавьте друга" : "Выберите друга", center, y, text());
				graphics.centeredText(font, size == 0 ? "Введите ник слева" : "Нажмите на ник слева", center, y + 16, textMuted());
			} else {
				boolean connected = onlineFriends.contains(selectedFriend.toLowerCase(Locale.ROOT));
				FriendRowButton.drawIdentity(graphics, font, selectedFriend,
						FriendRowButton.presence(connected, lastSeenFor(selectedFriend)), connected,
						right, layout.start() + (layout.spacious() ? 15 : 10), column - layout.removeWidth() - 4,
						layout.spacious() ? 30 : 18);
				if (layout.spacious()) {
					graphics.text(font, "Личное сообщение", right, layout.actionY(0) - 13, textMuted());
					graphics.text(font, "Игровая почта", right, layout.actionY(1) - 13, textMuted());
					graphics.text(font, "Перевод денег", right, layout.actionY(2) - 13, textMuted());
				}
			}
			if (layout.spacious()) {
				graphics.text(font, "Автоприём телепорта", right, layout.footer() - 29, textMuted());
			}
		}

		if (!status.empty()) {
			if (tab == Tab.BLACKLIST) {
				graphics.textWithWordWrap(font, Component.literal(status.text()), panelX + 14, height - 33,
						panelWidth - 28, status.color());
			} else {
				graphics.centeredText(font, font.plainSubstrByWidth(status.text(), panelWidth - 20), width / 2, height - 53, status.color());
			}
		}
	}

	private static Tooltip help(String text) {
		return Tooltip.create(Component.literal(text));
	}

	private String commandHelp(String action,
			Function<VanillaBoxSnapshot.CommandSnapshot, String> command) {
		String commandTemplate = CndlChatPlusClient.VANILLA_BOX_RUNTIME == null ? null
				: CndlChatPlusClient.VANILLA_BOX_RUNTIME.activeSnapshot()
						.map(VanillaBoxSnapshot::commands).map(command).orElse(null);
		return action + " — " + CommandTemplateDisplay.format(commandTemplate);
	}

	private boolean saveCurrentTab() {
		return switch (tab) {
			case BLACKLIST -> blacklistController.save();
			case FRIENDS -> friendsController.save();
		};
	}

	private void setStatus(String text, int color) {
		status.set(text, color);
	}

	private void rebuildContents() {
		clearWidgets();
		suggestionButtons.clear();
		friendSuggestionButtons.clear();
		nicknameBox = null;
		wordBox = null;
		friendNameBox = null;
		friendMessageBox = null;
		friendMailBox = null;
		friendAmountBox = null;
		init();
	}

	@Override
	protected void repositionElements() {
		rebuildContents();
	}

	@Override
	public void removed() {
		saveCurrentTab();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private enum Tab {
		BLACKLIST("Чёрный список", "Скрыть сообщения игроков или отфильтровать текст"),
		FRIENDS("Друзья", "Сохранить друзей и использовать команды Vanilla-box");

		private final String title;
		private final String help;

		Tab(String title, String help) {
			this.title = title;
			this.help = help;
		}
	}

	private enum BlacklistMode {
		NICKS,
		WORDS
	}

}
