package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

final class ChatChannelDetectionTest {
	private final ResponderConfig config = ResponderConfig.defaults();

	@Test
	void defaultsUsedByDetectorRemainCharacterized() {
		assertEquals("!", config.globalPrefix);
		assertEquals("(!),[g],[global],[глобальный],глобальный чат", config.globalMarkers);
		assertEquals("(клан),<клан>,〈клан〉,‹клан›", config.clanMarkers);
		assertEquals("[pm],[лс],личное сообщение,шепчет,->,→", config.privateMarkers);
	}

	@ParameterizedTest
	@CsvSource({
			"!сообщение, [Discord] User » [лс] (клан) (!) сообщение, GLOBAL",
			"!сообщение, [лс] (клан) (!) сообщение, PRIVATE",
			"!сообщение, (клан) (!) сообщение, CLAN",
			"!сообщение, обычное отображение, GLOBAL",
			"сообщение, [GLOBAL] Игрок: сообщение, GLOBAL",
			"сообщение, Игрок: сообщение, LOCAL"
	})
	void detectsChannelByMarkerPriority(String content, String displayed, ChatChannel expected) {
		assertEquals(expected, detect(content, displayed));
	}

	@Test
	void mandatoryParenthesizedMarkerDetectsGlobalChannel() {
		config.globalMarkers = "";
		assertEquals(ChatChannel.GLOBAL, detect("сообщение", "Игрок (!) сообщение"));
	}

	private ChatChannel detect(String content, String displayed) {
		VanillaBoxSnapshot snapshot = VanillaBoxSnapshot.from(
				VanillaBoxConfig.fromCompatible(config), 1);
		return new ChatChannelDetector(snapshot, CompiledParserSettings.compile(snapshot.parsers()))
				.detect(content, displayed);
	}
}
