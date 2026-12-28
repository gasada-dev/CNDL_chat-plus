package ru.gasada.cndlchatplus;

import java.util.List;
import java.nio.file.Path;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CndlChatPlusClient implements ClientModInitializer {
	public static final String MOD_ID = "cndl_chat_plus";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static final VanillaBoxConnectionGate CONNECTION_GATE = new VanillaBoxConnectionGate();
	public static ResponderConfig CONFIG;
	public static FriendLookupManager FRIEND_LOOKUP;
	static VanillaBoxRuntime VANILLA_BOX_RUNTIME;
	public static ServerCommandService SERVER_COMMANDS;
	public static FriendActionService FRIEND_ACTIONS;
	public static PlayerInfoService PLAYER_INFO;
	public static ChatTabController CHAT_TABS;
	public static ChatTimestamps CHAT_TIMESTAMPS;
	public static ChatDuplicateCollapser CHAT_DUPLICATES;
	public static ChatSearchState CHAT_SEARCH;
	public static TeleportRequestButton TELEPORT_REQUEST;
	public static MarriageHud MARRIAGE_HUD;
	private static int cleanupTicks;
	public static ChatAlertService CHAT_ALERTS;
	static final PrivateDialogs DIALOGS = new PrivateDialogs();
	public static ChatBookmarkStore CHAT_BOOKMARKS;
	private ChatVisibilityFilter visibilityFilter;
	private boolean calculatorRequested;

	@Override
	public void onInitializeClient() {
		PlatformBridgeNetworking.register();
		ConfigManager.LoadedConfig loadedConfig = ConfigManager.loadForBootstrap();
		CONFIG = loadedConfig.config();
		UpdateChecker updateChecker = new UpdateChecker();
		RuntimeResetCoordinator resetCoordinator = new RuntimeResetCoordinator();
		VANILLA_BOX_RUNTIME = new VanillaBoxRuntime(resetCoordinator);
		Path configDirectory = FabricLoader.getInstance().getConfigDir();
		ThemeManager.initialize(configDirectory);
		VanillaBoxConfigStore vanillaBoxStore = new VanillaBoxConfigStore(configDirectory);
		OutgoingChatService outgoingChatService = OutgoingChatService.forMinecraft(
				ignored -> { }, VANILLA_BOX_RUNTIME::generation);
		SERVER_COMMANDS = new ServerCommandService(VANILLA_BOX_RUNTIME, outgoingChatService,
				() -> Boolean.TRUE.equals(CONFIG.clanLookupEnabled));
		ChatBindService chatBinds = new ChatBindService(CONFIG, outgoingChatService);
		TELEPORT_REQUEST = new TeleportRequestButton(VANILLA_BOX_RUNTIME, SERVER_COMMANDS);
		resetCoordinator.register(TELEPORT_REQUEST::resetRuntimeState);
		TELEPORT_REQUEST.register();
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (!CONNECTION_GATE.active()) return InteractionResult.PASS;
			Minecraft minecraft = Minecraft.getInstance();
			if (!level.isClientSide() || hand != InteractionHand.MAIN_HAND || !(entity instanceof Player target)
					|| !altDown(minecraft) || ClientUi.currentScreen(minecraft) != null
					|| !NearbyPlayerMenuScreen.available()) {
				return InteractionResult.PASS;
			}
			String targetName = target.getName().getString();
			if (!PlayerNameValidator.validate(targetName).valid()) {
				return InteractionResult.PASS;
			}
			ClientUi.setScreen(minecraft, new NearbyPlayerMenuScreen(targetName));
			return InteractionResult.FAIL;
		});
		FRIEND_ACTIONS = new FriendActionService(VANILLA_BOX_RUNTIME, SERVER_COMMANDS, CONFIG);
		visibilityFilter = new ChatVisibilityFilter(VANILLA_BOX_RUNTIME,
				() -> Boolean.TRUE.equals(CONFIG.discordChatEnabled));
		ServerLookupCoordinator lookupCoordinator = new ServerLookupCoordinator();
		FRIEND_LOOKUP = new FriendLookupManager(VANILLA_BOX_RUNTIME, FRIEND_ACTIONS, System::currentTimeMillis,
				lookupCoordinator, PlatformBridgeNetworking::available,
				() -> Boolean.TRUE.equals(CONFIG.clanLookupEnabled));
		PLAYER_INFO = new PlayerInfoService(VANILLA_BOX_RUNTIME, PlatformBridgeNetworking::requestPlayerRelations,
				PlatformBridgeNetworking::available, FRIEND_LOOKUP,
				runnable -> net.minecraft.client.Minecraft.getInstance().execute(runnable));
		resetCoordinator.register(PLAYER_INFO::resetRuntimeState);
		FriendsHud friendsHud = new FriendsHud(VANILLA_BOX_RUNTIME);
		resetCoordinator.register(friendsHud::resetRuntimeState);
		resetCoordinator.register(FRIEND_LOOKUP::resetRuntimeState);
		friendsHud.register();
		MARRIAGE_HUD = new MarriageHud(VANILLA_BOX_RUNTIME, PLAYER_INFO, SERVER_COMMANDS, friendsHud,
				() -> Boolean.TRUE.equals(CONFIG.marriageGuiEnabled));
		resetCoordinator.register(MARRIAGE_HUD::resetRuntimeState);
		MARRIAGE_HUD.register();

		ChatMessageStore chatMessageStore = new ChatMessageStore(() -> CONFIG.chatHistoryLimit);
		ChatHistoryStore chatHistoryStore = new ChatHistoryStore(ConfigManager.chatHistoryDirectory());
		ChatHistoryCodec chatHistoryCodec = new ChatHistoryCodec();
		CHAT_TIMESTAMPS = new ChatTimestamps(() -> Boolean.TRUE.equals(CONFIG.chatTimestampsEnabled),
				() -> CONFIG.chatTimestampColor);
		CHAT_DUPLICATES = new ChatDuplicateCollapser(
				() -> Boolean.TRUE.equals(CONFIG.chatDuplicateCollapseEnabled));
		CHAT_TABS = new ChatTabController(new ChatTabClassifier(VANILLA_BOX_RUNTIME),
				() -> Boolean.TRUE.equals(CONFIG.chatTabsEnabled), CONFIG, CHAT_TIMESTAMPS);
		ChatTabBar.registerDrag();
		CustomChatOutgoingService customChatOutgoing = new CustomChatOutgoingService(CHAT_TABS,
				outgoingChatService, CndlChatPlusClient::showSendFailure);
		ClientSendMessageEvents.ALLOW_CHAT.register(message -> !customChatOutgoing.route(message));
		ClientSendMessageEvents.ALLOW_COMMAND.register(command -> {
			if (!"калькулятор".equalsIgnoreCase(command.strip())) return true;
			calculatorRequested = true;
			return false;
		});
		CHAT_SEARCH = new ChatSearchState(() -> Boolean.TRUE.equals(CONFIG.chatSearchEnabled));
		CHAT_ALERTS = new ChatAlertService(() -> Boolean.TRUE.equals(CONFIG.chatAlertsEnabled),
				CONFIG.chatAlertRules);
		ChatAlertHud chatAlertHud = new ChatAlertHud();
		chatAlertHud.register();
		CHAT_BOOKMARKS = new ChatBookmarkStore(ConfigManager.chatBookmarksDirectory());
		resetCoordinator.register(CHAT_TABS::resetRuntimeState);
		resetCoordinator.register(CHAT_TIMESTAMPS::resetRuntimeState);
		resetCoordinator.register(CHAT_DUPLICATES::reset);
		resetCoordinator.register(() -> ChatHighlight.mark(null, ChatAlertDecision.none()));

		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		KeyMapping openScreen = PlatformKeyMapping.register(new KeyMapping(
				"key.cndl_chat_plus.open",
				PlatformInput.keyType(),
				PlatformInput.nativeF8(),
				category));
		ClientLifecycleEvents.CLIENT_STOPPING.register(minecraft -> DIALOGS.disconnect());
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			if (++cleanupTicks >= 1200) {
				cleanupTicks = 0;
				DIALOGS.purgeExpired();
				if (CHAT_BOOKMARKS != null) CHAT_BOOKMARKS.purgeExpired();
			}
			DIALOGS.tick();
			// Чат закрывается после обработки команды.
			if (calculatorRequested) {
				calculatorRequested = false;
				if (minecraft.player != null) ClientUi.setScreen(minecraft, new CalculatorScreen());
			}
			boolean connectionActive = CONNECTION_GATE.active();
			while (openScreen.consumeClick()) {
				ClientUi.setScreen(minecraft, new ResponderScreen(CONFIG));
			}
			if (!connectionActive) {
				chatBinds.resetRuntimeState();
				return;
			}
			PLAYER_INFO.tick(minecraft);
			chatBinds.tick(minecraft);
			FRIEND_LOOKUP.tick(minecraft);
			friendsHud.tick(minecraft);
			MARRIAGE_HUD.tick(minecraft);
			updateChecker.tick(minecraft);
			TELEPORT_REQUEST.tick(minecraft);
			chatAlertHud.tick(minecraft);
		});

		ClientReceiveMessageEvents.ALLOW_CHAT.register((message, signedMessage, sender, chatType, timestamp) -> {
			if (!CONNECTION_GATE.active()) return true;
			boolean visible = FRIEND_LOOKUP.shouldShowSystemMessage(message, false)
					&& visibilityFilter.decide(message.getString(),
							sender == null ? null : sender.name()).visible();
			if (!visible) return false;
			triggerAlert(chatAlertHud, message, false);
			return allowIncoming(chatMessageStore, chatHistoryCodec, message, ChatDuplicateCollapser.Source.CHAT);
		});
		ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
			if (!CONNECTION_GATE.active()) return true;
			if (overlay) return true;
			boolean visible = FRIEND_LOOKUP.shouldShowSystemMessage(message, false)
					&& visibilityFilter.decide(message.getString()).visible();
			if (!visible) return false;
			if (ClientUi.currentScreen(Minecraft.getInstance()) instanceof MailInboxScreen inbox
					&& inbox.receive(message)) return false;
			triggerAlert(chatAlertHud, message, true);
			return allowIncoming(chatMessageStore, chatHistoryCodec, message,
					ChatDuplicateCollapser.Source.GAME);
		});

		ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, chatType, timestamp) -> {
			if (!CONNECTION_GATE.active()) return;
			recordIncoming(chatMessageStore, chatHistoryCodec, message, false);
		});
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!CONNECTION_GATE.active()) return;
			if (!overlay) {
				recordIncoming(chatMessageStore, chatHistoryCodec, message, true);
				TELEPORT_REQUEST.handleMessage(message.getString());
			}
		});

		ClientPlayConnectionEvents.JOIN.register((handler, sender, minecraft) -> {
			ServerData server = minecraft.getCurrentServer();
			ConfigOperationResult<VanillaBoxConfig> persisted = loadedConfig.vanillaBox().success()
					? vanillaBoxStore.load() : loadedConfig.vanillaBox();
			VanillaBoxConnectionGate.State connection = activateConnection(CONNECTION_GATE,
					VANILLA_BOX_RUNTIME, persisted, server == null ? null : server.ip);
			if (!connection.active()) {
				DIALOGS.disconnect();
				PlatformBridgeNetworking.disconnected();
				chatMessageStore.clear();
				chatAlertHud.resetRuntimeState();
				CHAT_SEARCH.clear();
				CHAT_BOOKMARKS.disconnect();
				chatBinds.resetRuntimeState();
				return;
			}
			chatAlertHud.resetRuntimeState();
			connectBookmarks(connection.normalizedAddress());
			DIALOGS.connect(configDirectory.resolve("cndl-chat-plus-messenger"), connection.normalizedAddress());
			restoreChatHistory(chatMessageStore, chatHistoryStore, chatHistoryCodec,
					connection.normalizedAddress(), minecraft);
			PlatformBridgeNetworking.connected();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, minecraft) -> {
			DIALOGS.disconnect();
			VanillaBoxConnectionGate.State connection = CONNECTION_GATE.state();
			PlatformBridgeNetworking.disconnected();
			if (connection.active()) {
				saveChatHistory(chatMessageStore, chatHistoryStore, connection.normalizedAddress());
				CHAT_BOOKMARKS.disconnect();
			} else {
				chatMessageStore.clear();
				CHAT_BOOKMARKS.disconnect();
			}
			CHAT_SEARCH.clear();
			chatAlertHud.resetRuntimeState();
			chatBinds.resetRuntimeState();
			disconnect(CONNECTION_GATE, VANILLA_BOX_RUNTIME);
		});
	}

	static VanillaBoxConnectionGate.State activateConnection(VanillaBoxConnectionGate gate,
			VanillaBoxRuntime runtime, ConfigOperationResult<VanillaBoxConfig> persisted, String address) {
		VanillaBoxConnectionGate.State connection = gate.join(address);
		if (!connection.active() || !persisted.success()) {
			runtime.clear();
			gate.disconnect();
			return gate.state();
		}
		try {
			runtime.activate(persisted.value());
			return connection;
		} catch (RuntimeException error) {
			LOGGER.error("Не удалось активировать конфигурацию Vanilla-box", error);
			runtime.clear();
			gate.disconnect();
			return gate.state();
		}
	}

	static void disconnect(VanillaBoxConnectionGate gate, VanillaBoxRuntime runtime) {
		runtime.clear();
		gate.disconnect();
	}

	private static boolean altDown(Minecraft minecraft) {
		return PlatformInput.altDown(minecraft);
	}

	private static void showSendFailure(CustomChatOutgoingService.FailedMessage failed) {
		Component notice = Component.literal("Не отправлено: " + failed.error() + " ")
				.withStyle(ChatFormatting.RED)
				.append(Component.literal("[Вернуть команду]").withStyle(style -> style
						.withColor(ChatFormatting.YELLOW)
						.withClickEvent(new ClickEvent.SuggestCommand("/" + failed.command()))))
				.append(Component.literal(" [Копировать текст]").withStyle(style -> style
						.withColor(ChatFormatting.YELLOW)
						.withClickEvent(new ClickEvent.CopyToClipboard(failed.text()))));
		CHAT_TABS.showLocalNotice(notice);
		ChatAccess.addMessage(ChatAccess.chat(Minecraft.getInstance()), notice);
	}

	private static void triggerAlert(ChatAlertHud hud, Component message, boolean fromGame) {
		String text = message.getString();
		ChatTab tab = CHAT_TABS.classify(text, fromGame);
		VanillaBoxSnapshot snapshot = VANILLA_BOX_RUNTIME.activeSnapshot().orElse(null);
		if (snapshot == null) return;
		String own = Minecraft.getInstance().getUser().getName();
		ChatAlertDecision decision = CHAT_ALERTS.handle(text, tab, snapshot.compiledParsers());
		ChatHighlight.mark(message, decision);
		hud.handle(decision, text, ChatTabSource.notifyChannel(CONFIG, tab, text, own, snapshot));
		if (tab == ChatTab.PRIVATE) DIALOGS.record(text, own, System.currentTimeMillis(), false);
	}

	private static boolean allowIncoming(ChatMessageStore store, ChatHistoryCodec codec,
			Component message, ChatDuplicateCollapser.Source source) {
		ChatDuplicateCollapser.Decision decision = CHAT_DUPLICATES.incoming(message, source);
		if (!decision.duplicate()) return true;

		long now = System.currentTimeMillis();
		Component replacement = CHAT_TIMESTAMPS.counted(decision.displayedBase(), decision.count(), now);
		Object chat = ChatAccess.chat(Minecraft.getInstance());
		if (!((ChatDuplicateAccess) chat).gasada$replaceLatest(decision.expectedDisplayed(), replacement)) {
			CHAT_DUPLICATES.replacementFailed(message, source);
			return true;
		}
		CHAT_TABS.remapComponent(decision.expectedDisplayed(), replacement);
		CHAT_DUPLICATES.replacementSucceeded(decision.replacementRaw(), replacement, decision.count());
		var display = (ChatTabFilterAccess) chat;
		if (!display.gasada$deferDisplay()) display.gasada$refreshTrimmed();
		if (source == ChatDuplicateCollapser.Source.GAME) {
			TELEPORT_REQUEST.handleMessage(message.getString());
		}

		if (Boolean.TRUE.equals(CONFIG.chatHistoryEnabled)) {
			String expectedJson = codec.toJson(decision.expectedRaw());
			String json = codec.toJson(decision.replacementRaw());
			if (expectedJson != null && json != null) store.replaceLast(expectedJson, now, json);
		}
		return false;
	}

	private static void recordIncoming(ChatMessageStore store, ChatHistoryCodec codec, Component message,
			boolean fromGame) {
		if (CHAT_TABS.enabled()) {
			CHAT_TABS.recordMessage(message, fromGame);
		}
		if (Boolean.TRUE.equals(CONFIG.chatHistoryEnabled)) {
			String json = codec.toJson(message);
			if (json != null) {
				ChatTab tab = CHAT_TABS.classify(message.getString(), fromGame);
				store.add(new ChatHistoryEntry(System.currentTimeMillis(), json, tab));
			}
		}
	}

	private static void restoreChatHistory(ChatMessageStore store, ChatHistoryStore historyStore,
			ChatHistoryCodec codec, String address, Minecraft minecraft) {
		if (!Boolean.TRUE.equals(CONFIG.chatHistoryEnabled) || !Boolean.TRUE.equals(CONFIG.chatHistoryPersist)) {
			return;
		}
		String key = ChatHistoryStore.fileKey(address);
		List<ChatHistoryEntry> entries = historyStore.load(key);
		int firstVisible = Math.max(0, entries.size() - CONFIG.chatHistoryLimit);
		for (int index = 0; index < entries.size(); index++) {
			ChatHistoryEntry entry = entries.get(index);
			if (index < firstVisible && entry.tab() != null && entry.tab() != ChatTab.PRIVATE) continue;
			Component component = codec.fromJson(entry.json());
			if (component != null) {
				String text = component.getString();
				ChatTab tab = entry.tab() == null ? CHAT_TABS.classify(text, false) : entry.tab();
				if (tab == ChatTab.PRIVATE) {
					DIALOGS.record(text, minecraft.getUser().getName(), entry.timestamp(), true);
				}
				if (index < firstVisible) continue;
				component = ChatHighlight.style(component, CHAT_ALERTS.handle(text, tab, VANILLA_BOX_RUNTIME.activeSnapshot()
						.map(VanillaBoxSnapshot::compiledParsers).orElse(null)));
				Component stamped = CHAT_TIMESTAMPS.restored(component, entry.timestamp());
				CHAT_TABS.mapRestoredSource(stamped, entry.tab() == ChatTab.SYSTEM);
				ChatAccess.addMessage(ChatAccess.chat(minecraft), stamped);
				store.add(entry);
			}
		}
	}

	private static void saveChatHistory(ChatMessageStore store, ChatHistoryStore historyStore, String address) {
		String key = Boolean.TRUE.equals(CONFIG.chatHistoryEnabled)
				&& Boolean.TRUE.equals(CONFIG.chatHistoryPersist) ? ChatHistoryStore.fileKey(address) : null;
		if (key != null && !historyStore.save(key, store.snapshot())) {
			LOGGER.warn("История чата для текущего сервера не сохранена");
		}
		store.clear();
	}

	private static void connectBookmarks(String address) {
		CHAT_BOOKMARKS.connect(ChatHistoryStore.fileKey(address), address);
	}

}
