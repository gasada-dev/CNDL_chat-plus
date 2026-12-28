package ru.gasada.cndlchatplus;

import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;

public final class ServerCommandService {
	private final VanillaBoxRuntime runtime;
	private final OutgoingChatService outgoing;
	private final BooleanSupplier lookupEnabled;

	public ServerCommandService(VanillaBoxRuntime runtime, OutgoingChatService outgoing) {
		this(runtime, outgoing, () -> true);
	}

	public ServerCommandService(VanillaBoxRuntime runtime, OutgoingChatService outgoing,
			BooleanSupplier lookupEnabled) {
		this.runtime = runtime;
		this.outgoing = outgoing;
		this.lookupEnabled = lookupEnabled;
	}

	public CommandResult ignorePlayer(String player) {
		return playerCommand(CommandTemplateValidator.CommandType.IGNORE_PLAYER, command("ignorePlayer"), player);
	}

	public CommandResult lookupFriend(String player) {
		if (!lookupEnabled.getAsBoolean()) {
			return CommandResult.failure("Клан-поиск отключён в настройках");
		}
		return playerCommand(CommandTemplateValidator.CommandType.LOOKUP_FRIEND, command("lookupFriend"), player);
	}

	public CommandResult privateMessage(String player, String message) {
		return messageCommand(CommandTemplateValidator.CommandType.PRIVATE_MESSAGE,
				command("privateMessage"), player, message, MessageValidator.MessageType.PRIVATE_MESSAGE);
	}

	public CommandResult pay(String player, String amount) {
		PlayerNameValidator.ValidationResult playerResult = PlayerNameValidator.validate(player);
		if (!playerResult.valid()) {
			return CommandResult.failure(playerResult.errorMessage());
		}
		AmountValidator.AmountValidationResult amountResult = AmountValidator.validate(amount);
		if (!amountResult.valid()) {
			return CommandResult.failure(amountResult.errorMessage());
		}
		return expandAndSend(CommandTemplateValidator.CommandType.PAY, command("pay"),
				Map.of("player", player, "amount", amountResult.normalizedAmount()));
	}

	public CommandResult call(String player) {
		return playerCommand(CommandTemplateValidator.CommandType.CALL, command("call"), player);
	}

	public CommandResult mail(String player, String message) {
		return messageCommand(CommandTemplateValidator.CommandType.MAIL,
				command("mail"), player, message, MessageValidator.MessageType.MAIL);
	}

	CommandResult readMail() {
		return mailboxCommand("mail read");
	}

	CommandResult clearMail() {
		return mailboxCommand("mail clear");
	}

	private CommandResult mailboxCommand(String action) {
		// Only the standard mail plugin has known read and clear subcommands.
		if (command("mail").map(String::trim).filter(ServerCommandSettings.STANDARD_MAIL::equals).isEmpty()) {
			return CommandResult.failure("Чтение и очистка почты недоступны на этом сервере");
		}
		return sendCommand(action);
	}

	public CommandResult acceptTeleport() {
		return expandAndSend(CommandTemplateValidator.CommandType.ACCEPT_TELEPORT,
				command("acceptTeleport"), Map.of());
	}

	OutgoingChatService.SendResult acceptTeleport(String player,
			java.util.function.Consumer<OutgoingChatService.SendResult> completion) {
		PlayerNameValidator.ValidationResult name = PlayerNameValidator.validate(player);
		Optional<String> template = command("acceptTeleport");
		CommandTemplateValidator.ValidationResult validation = CommandTemplateValidator.validate(
				template.orElse(""), CommandTemplateValidator.CommandType.ACCEPT_TELEPORT);
		if (!name.valid() || !validation.valid()) {
			var failure = new OutgoingChatService.SendResult(OutgoingChatService.SendState.FAILED,
					!name.valid() ? name.errorMessage() : validation.errorMessage());
			completion.accept(failure);
			return failure;
		}
		return outgoing.sendCommand(validation.normalizedTemplate() + " " + player, completion);
	}

	public CommandResult addToProtection(String player) {
		return playerCommand(CommandTemplateValidator.CommandType.PROTECTION_ADD,
				command("protectionAdd"), player);
	}

	public CommandResult removeFromProtection(String player) {
		return playerCommand(CommandTemplateValidator.CommandType.PROTECTION_REMOVE,
				command("protectionRemove"), player);
	}

	public CommandResult psKick(String player) {
		return playerCommand(CommandTemplateValidator.CommandType.PS_KICK, command("psKick"), player);
	}

	public CommandResult addTraderTrusted(String player) {
		return playerCommand(CommandTemplateValidator.CommandType.TRADER_TRUSTED_ADD,
				command("traderTrustedAdd"), player);
	}

	public CommandResult removeTraderTrusted(String player) {
		return playerCommand(CommandTemplateValidator.CommandType.TRADER_TRUSTED_REMOVE,
				command("traderTrustedRemove"), player);
	}

	public CommandResult claimFly() {
		return expandAndSend(CommandTemplateValidator.CommandType.CLAIM_FLY, command("claimFly"), Map.of());
	}

	public CommandResult enderChest() {
		return expandAndSend(CommandTemplateValidator.CommandType.ENDER_CHEST, command("enderChest"), Map.of());
	}

	public CommandResult marryKiss() {
		return expandAndSend(CommandTemplateValidator.CommandType.MARRY_KISS, command("marryKiss"), Map.of());
	}

	public CommandResult marryHome() {
		return expandAndSend(CommandTemplateValidator.CommandType.MARRY_HOME, command("marryHome"), Map.of());
	}

	public CommandResult marryTp() {
		return expandAndSend(CommandTemplateValidator.CommandType.MARRY_TP, command("marryTp"), Map.of());
	}

	public Optional<String> privateMessageDraft(String player) {
		return playerDraft(CommandTemplateValidator.CommandType.PRIVATE_MESSAGE,
				command("privateMessage"), player, "message");
	}

	public Optional<String> payDraft(String player) {
		return playerDraft(CommandTemplateValidator.CommandType.PAY, command("pay"), player, "amount");
	}

	public Optional<String> mailDraft(String player) {
		return playerDraft(CommandTemplateValidator.CommandType.MAIL, command("mail"), player, "message");
	}

	public boolean supports(CommandTemplateValidator.CommandType type) {
		Optional<String> template = switch (type) {
			case IGNORE_PLAYER -> command("ignorePlayer");
			case LOOKUP_FRIEND -> command("lookupFriend");
			case PRIVATE_MESSAGE -> command("privateMessage");
			case PAY -> command("pay");
			case CALL -> command("call");
			case MAIL -> command("mail");
			case PROTECTION_ADD -> command("protectionAdd");
			case PROTECTION_REMOVE -> command("protectionRemove");
			case PS_KICK -> command("psKick");
			case TRADER_TRUSTED_ADD -> command("traderTrustedAdd");
			case TRADER_TRUSTED_REMOVE -> command("traderTrustedRemove");
			case ACCEPT_TELEPORT -> command("acceptTeleport");
			case CLAIM_FLY -> command("claimFly");
			case ENDER_CHEST -> command("enderChest");
			case MARRY_KISS -> command("marryKiss");
			case MARRY_HOME -> command("marryHome");
			case MARRY_TP -> command("marryTp");
		};
		return template.filter(value -> CommandTemplateValidator.validate(value, type).valid()).isPresent();
	}

	public boolean supportsDraft(CommandTemplateValidator.CommandType type) {
		String placeholder = switch (type) {
			case PRIVATE_MESSAGE, MAIL -> "message";
			case PAY -> "amount";
			default -> null;
		};
		if (placeholder == null) return false;
		Optional<String> template = switch (type) {
			case PRIVATE_MESSAGE -> command("privateMessage");
			case PAY -> command("pay");
			case MAIL -> command("mail");
			default -> Optional.empty();
		};
		return template.filter(value -> {
			CommandTemplateValidator.ValidationResult validation = CommandTemplateValidator.validate(value, type);
			return validation.valid() && validation.normalizedTemplate().endsWith("{" + placeholder + "}");
		}).isPresent();
	}

	private Optional<String> playerDraft(CommandTemplateValidator.CommandType type, Optional<String> template,
			String player, String remainingPlaceholder) {
		PlayerNameValidator.ValidationResult playerResult = PlayerNameValidator.validate(player);
		if (!playerResult.valid() || template.isEmpty()) {
			return Optional.empty();
		}
		CommandTemplateValidator.ValidationResult validation = CommandTemplateValidator.validate(template.get(), type);
		if (!validation.valid()) {
			return Optional.empty();
		}
		if (!validation.normalizedTemplate().endsWith("{" + remainingPlaceholder + "}")) {
			return Optional.empty();
		}
		String command = validation.normalizedTemplate().replace("{player}", player)
				.replace("{" + remainingPlaceholder + "}", "");
		return Optional.of("/" + command);
	}

	private CommandResult playerCommand(CommandTemplateValidator.CommandType type,
			Optional<String> template, String player) {
		PlayerNameValidator.ValidationResult playerResult = PlayerNameValidator.validate(player);
		if (!playerResult.valid()) {
			return CommandResult.failure(playerResult.errorMessage());
		}
		return expandAndSend(type, template, Map.of("player", player));
	}

	private CommandResult messageCommand(CommandTemplateValidator.CommandType type, Optional<String> template,
			String player, String message, MessageValidator.MessageType messageType) {
		PlayerNameValidator.ValidationResult playerResult = PlayerNameValidator.validate(player);
		if (!playerResult.valid()) {
			return CommandResult.failure(playerResult.errorMessage());
		}
		MessageValidator.ValidationResult messageResult = MessageValidator.validate(message, messageType);
		if (!messageResult.valid()) {
			return CommandResult.failure(messageResult.errorMessage());
		}
		return expandAndSend(type, template, Map.of("player", player, "message", message.trim()));
	}

	private CommandResult expandAndSend(CommandTemplateValidator.CommandType type, Optional<String> template,
			Map<String, String> values) {
		if (template.isEmpty() || template.get().isBlank()) {
			return CommandResult.failure("Команда отсутствует в конфигурации Vanilla-box");
		}
		CommandTemplateValidator.ValidationResult validation = CommandTemplateValidator.validate(template.get(), type);
		if (!validation.valid()) {
			return CommandResult.failure(validation.errorMessage());
		}
		String command = validation.normalizedTemplate();
		for (var entry : values.entrySet()) {
			command = command.replace("{" + entry.getKey() + "}", entry.getValue());
		}
		return sendCommand(command);
	}

	private CommandResult sendCommand(String command) {
		OutgoingChatService.SendResult sent = outgoing.sendCommand(command);
		return sent.success() ? CommandResult.ok() : CommandResult.failure(sent.errorMessage());
	}

	private Optional<String> command(String name) {
		return runtime.activeSnapshot().map(VanillaBoxSnapshot::commands).map(commands -> switch (name) {
			case "ignorePlayer" -> commands.ignorePlayer();
			case "lookupFriend" -> commands.lookupFriend();
			case "privateMessage" -> commands.privateMessage();
			case "pay" -> commands.pay();
			case "call" -> commands.call();
			case "mail" -> commands.mail();
			case "acceptTeleport" -> commands.acceptTeleport();
			case "protectionAdd" -> commands.protectionAdd();
			case "protectionRemove" -> commands.protectionRemove();
			case "psKick" -> commands.psKick();
			case "traderTrustedAdd" -> commands.traderTrustedAdd();
			case "traderTrustedRemove" -> commands.traderTrustedRemove();
			case "claimFly" -> commands.claimFly();
			case "enderChest" -> commands.enderChest();
			case "marryKiss" -> commands.marryKiss();
			case "marryHome" -> commands.marryHome();
			case "marryTp" -> commands.marryTp();
			default -> "";
		});
	}

	public record CommandResult(boolean success, String errorMessage) {
		private static CommandResult ok() {
			return new CommandResult(true, "");
		}

		private static CommandResult failure(String errorMessage) {
			return new CommandResult(false, errorMessage);
		}
	}
}
