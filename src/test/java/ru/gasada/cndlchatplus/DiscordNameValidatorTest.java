package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

final class DiscordNameValidatorTest {
	@ParameterizedTest
	@ValueSource(strings = {"Игрок_玩家42", "  ÄName  "})
	void acceptsUnicodeAndTrimsSurroundingSpaces(String value) {
		assertTrue(DiscordNameValidator.validate(value).valid());
	}

	@ParameterizedTest
	@ValueSource(strings = {"я", "𐐀"})
	void limitsNamesToThirtyTwoCodePoints(String letter) {
		String name = letter.repeat(32);
		assertTrue(DiscordNameValidator.validate(name).valid());
		assertInvalid(name + letter);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {"   ", "Discord Name", "Name\r", "Name\n", "Name\0", "Name\u0001",
			"name-tag", "name#1"})
	void rejectsInvalidNames(String value) {
		assertInvalid(value);
	}

	private static void assertInvalid(String value) {
		DiscordNameValidator.ValidationResult result = DiscordNameValidator.validate(value);
		assertFalse(result.valid());
		assertFalse(result.errorMessage().isBlank());
	}
}
