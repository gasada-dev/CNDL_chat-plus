package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

final class UpdateCheckerSecurityTest {
	private static final String RELEASE = """
			{"project_id":"Ds5y4aj2","version_number":"1.8.3","version_type":"release","status":"listed",
			"loaders":["fabric"],"game_versions":["26.2"],"changelog":"Изменения",
			"files":[{"primary":true,"filename":"CNDL_chat+-1.8.3-mc26.2.jar","url":"https://example.org"}]}
			""";

	@Test
	void selectsNewestCompatibleReleaseAndOnlyOpensModrinth() {
		String versions = "https://modrinth.com/mod/cndl_chat-plus/versions";
		assertEquals(versions, UpdateChecker.VERSIONS_URL);
		for (String game : new String[] {"1.21.11", "26.2", "26.3"}) {
			String release = RELEASE.replace("26.2", game);
			String json = "[" + release + "," + release.replace("1.8.3", "1.10.0") + "," + release + "]";
			assertEquals(new UpdateChecker.UpdateInfo("1.10.0", "Изменения"),
					UpdateChecker.parseRelease(json.getBytes(StandardCharsets.UTF_8), game));
			assertEquals("api.modrinth.com", UpdateChecker.releaseUri(game).getHost());
			assertEquals("loaders=[\"fabric\"]&game_versions=[\"" + game + "\"]", UpdateChecker.releaseUri(game).getQuery());
			assertEquals(versions + "?g=" + game, UpdateChecker.versionsFor(game).toString());
		}
	}

	@Test
	void skipsUnpublishedIncompatibleOrMismatchedFiles() {
		for (String invalid : new String[] {
				RELEASE.replace("Ds5y4aj2", "another"),
				RELEASE.replace("listed", "unlisted"),
				RELEASE.replace("\"release\"", "\"beta\""),
				RELEASE.replace("fabric", "forge"),
				RELEASE.replace("26.2", "26.3"),
				RELEASE.replace("mc26.2", "mc26.3"),
				RELEASE.replace("true", "false"),
				RELEASE.replace("1.8.3", "invalid"),
				RELEASE.replace("Изменения", "я".repeat(UpdateChecker.MAX_RELEASE_NOTES_BYTES / 2 + 1))
		}) {
			assertNull(parse("[" + invalid + "]"));
			assertEquals("1.8.3", parse("[" + invalid + "," + RELEASE + "]").version());
		}
	}

	@Test
	void rejectsMalformedAndOversizedResponses() {
		assertNull(parse("not json"));
		assertNull(parse("[]"));
		assertNull(parse(RELEASE));
		assertNull(UpdateChecker.parseRelease(new byte[] {(byte) 0xC3, 0x28}, "26.2"));
		assertNull(UpdateChecker.parseRelease(new byte[UpdateChecker.MAX_BODY_BYTES + 1], "26.2"));
		assertTrue(UpdateChecker.isAllowedContentType("application/json; charset=utf-8"));
		assertFalse(UpdateChecker.isAllowedContentType("text/html"));
	}

	private static UpdateChecker.UpdateInfo parse(String json) {
		return UpdateChecker.parseRelease(json.getBytes(StandardCharsets.UTF_8), "26.2");
	}
}
