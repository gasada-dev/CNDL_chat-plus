package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

final class ServerCommandServiceTest {
	private FakeTransport transport;
	private VanillaBoxRuntime runtime;
	private ServerCommandService commands;

	@BeforeEach
	void setUp() {
		transport = new FakeTransport();
		OutgoingChatService outgoing = new OutgoingChatService(transport, ignored -> { });
		runtime = new VanillaBoxRuntime(new RuntimeResetCoordinator());
		VanillaBoxConfig config = VanillaBoxConfig.empty();
		config.commands = ServerCommandSettings.vanillaBoxDefaults();
		config.parsers = ParserSettings.vanillaBoxDefaults();
		runtime.activate(config);
		commands = new ServerCommandService(runtime, outgoing);
	}

	@Test
	void buildsEveryCommandFromVanillaBoxSnapshot() {
		assertTrue(commands.ignorePlayer("Player_1").success());
		assertTrue(commands.lookupFriend("Player_1").success());
		assertTrue(commands.privateMessage("Player_1", "hello").success());
		assertTrue(commands.pay("Player_1", "10,25").success());
		assertTrue(commands.call("Player_1").success());
		assertTrue(commands.mail("Player_1", "offline hello").success());
		assertTrue(commands.readMail().success());
		assertTrue(commands.clearMail().success());
		assertTrue(commands.acceptTeleport().success());
		assertTrue(commands.addToProtection("Player_1").success());
		assertTrue(commands.removeFromProtection("Player_1").success());
		assertTrue(commands.psKick("Player_1").success());
		assertTrue(commands.addTraderTrusted("Player_1").success());
		assertTrue(commands.removeTraderTrusted("Player_1").success());
		assertTrue(commands.claimFly().success());
		assertTrue(commands.enderChest().success());
		assertTrue(commands.marryKiss().success());
		assertTrue(commands.marryHome().success());
		assertTrue(commands.marryTp().success());

		assertEquals(List.of(
				"ignoreplayer Player_1",
				"clan lookup Player_1",
				"w Player_1 hello",
				"pay Player_1 10.25",
				"call Player_1",
				"mail send Player_1 offline hello",
				"mail read",
				"mail clear",
				"tpaccept",
				"ps add Player_1",
				"ps remove Player_1",
				"pskick Player_1",
				"vm trusted add Player_1",
				"vm trusted remove Player_1",
				"claimfly",
				"enderchest",
				"marry kiss",
				"marry home",
				"marry tp"), transport.commands);
	}

	@Test
	void mailboxActionsRequireStandardMailAndLiveConnection() {
		transport.connected = false;
		assertFalse(commands.readMail().success());
		assertFalse(commands.clearMail().success());
		transport.connected = true;
		runtime.clear();
		assertFalse(commands.readMail().success());
		assertFalse(commands.clearMail().success());
		var config = VanillaBoxConfig.empty();
		config.commands = ServerCommandSettings.vanillaBoxDefaults();
		config.commands.mail = "letter {player} {message}";
		runtime.activate(config);
		assertFalse(commands.readMail().success());
		assertFalse(commands.clearMail().success());
		assertTrue(transport.commands.isEmpty());
		assertTrue(transport.chats.isEmpty());
	}

	@Test
	void psKickUsesOnlyTheActiveSnapshotTemplate() {
		assertTrue(commands.supports(CommandTemplateValidator.CommandType.PS_KICK));
		assertFalse(commands.supportsDraft(CommandTemplateValidator.CommandType.PS_KICK));
		VanillaBoxConfig custom = configWithCommands();
		custom.commands.psKick = "custom kick {player}";
		runtime.activate(custom);
		custom.commands.psKick = "must not leak {player}";

		assertTrue(commands.supports(CommandTemplateValidator.CommandType.PS_KICK));
		assertTrue(commands.psKick("Player_1").success());
		assertEquals(List.of("custom kick Player_1"), transport.commands);
	}

	@Test
	void psKickRejectsInvalidPlayersBeforeTransport() {
		for (String player : new String[] { null, "", "bad player", "Player\n1", "Player;op", "Игрок" }) {
			assertFalse(commands.psKick(player).success());
		}
		assertTrue(transport.commands.isEmpty());
	}

	@Test
	void psKickMissingOrInvalidTemplateNeverFallsBackToDefaults() {
		for (String template : new String[] { null, "", " ", "pskick", "pskick {unknown}",
				"pskick {player} {amount}", "/pskick {player}", "pskick {player}\nother" }) {
			VanillaBoxConfig config = configWithCommands();
			config.commands.psKick = template;
			runtime.activate(config);

			assertFalse(commands.supports(CommandTemplateValidator.CommandType.PS_KICK));
			assertFalse(commands.psKick("Player_1").success());
		}
		assertTrue(transport.commands.isEmpty());
	}

	@Test
	void psKickDoesNotSendWithoutActiveRuntimeOrConnection() {
		runtime.clear();
		assertFalse(commands.supports(CommandTemplateValidator.CommandType.PS_KICK));
		assertFalse(commands.psKick("Player_1").success());
		runtime.activate(configWithCommands());
		transport.connected = false;
		assertFalse(commands.psKick("Player_1").success());
		assertTrue(transport.commands.isEmpty());
	}

	@Test
	void missingCommandNeverFallsBackToVanillaBox() {
		VanillaBoxConfig empty = VanillaBoxConfig.empty();
		empty.parsers = ParserSettings.vanillaBoxDefaults();
		runtime.activate(empty);
		ServerCommandService.CommandResult result = commands.call("Player_1");
		assertFalse(result.success());
		assertTrue(result.errorMessage().contains("отсутствует"));
		assertTrue(transport.commands.isEmpty());
	}

	@Test
	void arbitraryServerAllowsClanLookup() {
		VanillaBoxConnectionGate gate = new VanillaBoxConnectionGate();
		gate.join("example.org");
		OutgoingChatService outgoing = new OutgoingChatService(transport, ignored -> { }, gate::active);
		commands = new ServerCommandService(runtime, outgoing);

		assertTrue(commands.lookupFriend("Player_1").success());
		assertEquals(List.of("clan lookup Player_1"), transport.commands);
	}

	@Test
	void disabledLookupNeverSendsClanLookup() {
		OutgoingChatService outgoing = new OutgoingChatService(transport, ignored -> { });
		ServerCommandService disabled = new ServerCommandService(runtime, outgoing, () -> false);

		assertFalse(disabled.lookupFriend("Player_1").success());
		assertTrue(transport.commands.isEmpty());
	}

	@Test
	void placeholderFreeCommandsUseOnlyTheActiveSnapshot() {
		VanillaBoxConfig custom = VanillaBoxConfig.empty();
		custom.commands.claimFly = "customfly";
		runtime.activate(custom);

		assertTrue(commands.claimFly().success());
		assertFalse(commands.enderChest().success());
		assertTrue(commands.supports(CommandTemplateValidator.CommandType.CLAIM_FLY));
		assertFalse(commands.supports(CommandTemplateValidator.CommandType.ENDER_CHEST));
		assertEquals(List.of("customfly"), transport.commands);
	}

	@Test
	void rejectsInvalidPlayerMessageAndAmountBeforeTransport() {
		assertFalse(commands.call("Игрок").success());
		assertFalse(commands.privateMessage("Player", "line\nbreak").success());
		assertFalse(commands.pay("Player", "0").success());
		assertFalse(commands.pay("Player", "1e3").success());
		assertTrue(transport.commands.isEmpty());
	}

	@Test
	void rejectsInvalidCommandTemplateAndDisconnectedTransport() {
		VanillaBoxConfig invalid = VanillaBoxConfig.empty();
		invalid.commands.call = "call {unknown}";
		invalid.parsers = ParserSettings.vanillaBoxDefaults();
		runtime.activate(invalid);
		assertFalse(commands.call("Player").success());
		transport.connected = false;
		runtime.activate(configWithCommands());
		assertFalse(commands.call("Player").success());
		assertTrue(transport.commands.isEmpty());
	}

	@Test
	void outgoingServiceIsSingleTransportPointForChatAndCommands() {
		List<String> recorded = new ArrayList<>();
		OutgoingChatService outgoing = new OutgoingChatService(transport, recorded::add);
		assertTrue(outgoing.sendChat("  hello  ").success());
		assertTrue(outgoing.sendCommand("say hello").success());
		assertFalse(outgoing.sendCommand("/say hidden slash").success());
		assertEquals(List.of("hello"), transport.chats);
		assertEquals(List.of("say hello"), transport.commands);
		assertEquals(List.of("hello", "/say hello"), recorded);
	}

	@Test
	void targetedTeleportValidatesPlayerAndConfiguredCommand() {
		List<OutgoingChatService.SendResult> results = new ArrayList<>();
		assertTrue(commands.acceptTeleport("Player_1", results::add).success());
		assertEquals(OutgoingChatService.SendState.SENT, results.getFirst().state());
		assertEquals(List.of("tpaccept Player_1"), transport.commands);
		assertFalse(commands.acceptTeleport("bad player", results::add).success());
		runtime.activate(VanillaBoxConfig.empty());
		assertFalse(commands.acceptTeleport("Player_1", results::add).success());
		assertEquals(1, transport.commands.size());
	}

	@Test
	void acceptsTeleportThroughConfiguredCommand() {
		VanillaBoxConfig config = configWithCommands();
		config.commands.acceptTeleport = "tpaccept";
		runtime.activate(config);

		assertTrue(commands.acceptTeleport().success());
		assertEquals(List.of("tpaccept"), transport.commands);
	}

	@Test
	void buildsValidatedDraftsWithoutSending() {
		assertEquals("/w Player_1 ", commands.privateMessageDraft("Player_1").orElseThrow());
		assertEquals("/pay Player_1 ", commands.payDraft("Player_1").orElseThrow());
		assertEquals("/mail send Player_1 ", commands.mailDraft("Player_1").orElseThrow());
		assertTrue(transport.commands.isEmpty());
	}

	@Test
	void missingOrInvalidDraftCommandTemplateFailsClosed() {
		VanillaBoxConfig empty = VanillaBoxConfig.empty();
		runtime.activate(empty);

		assertTrue(commands.privateMessageDraft("Player_1").isEmpty());
		assertTrue(commands.payDraft("bad player").isEmpty());
		assertFalse(commands.supports(CommandTemplateValidator.CommandType.CALL));
	}

	@Test
	void draftRequiresInputPlaceholderAtEnd() {
		VanillaBoxConfig config = configWithCommands();
		config.commands.privateMessage = "tell {message} to {player}";
		runtime.activate(config);

		assertTrue(commands.privateMessageDraft("Player_1").isEmpty());
		assertFalse(commands.supportsDraft(CommandTemplateValidator.CommandType.PRIVATE_MESSAGE));
	}

	private static VanillaBoxConfig configWithCommands() {
		VanillaBoxConfig config = VanillaBoxConfig.empty();
		config.commands = ServerCommandSettings.vanillaBoxDefaults();
		config.parsers = ParserSettings.vanillaBoxDefaults();
		return config;
	}

	private static final class FakeTransport implements OutgoingChatService.Transport {
		private boolean connected = true;
		private final List<String> chats = new ArrayList<>();
		private final List<String> commands = new ArrayList<>();

		@Override
		public boolean connected() {
			return connected;
		}

		@Override
		public void execute(Runnable action) {
			action.run();
		}

		@Override
		public void sendChat(String message) {
			chats.add(message);
		}

		@Override
		public void sendCommand(String command) {
			commands.add(command);
		}
	}
}
