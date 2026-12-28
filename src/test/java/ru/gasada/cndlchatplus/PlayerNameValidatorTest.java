package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

final class PlayerNameValidatorTest {
	@ParameterizedTest
	@ValueSource(strings = {"Player_123", "A123456789012345"})
	void acceptsAsciiNamesUpToSixteenCharacters(String value) {
		assertTrue(PlayerNameValidator.validate(value).valid());
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {"A1234567890123456", " Player", "Player Name", "Player\nName", "Игрок"})
	void rejectsInvalidNames(String value) {
		PlayerNameValidator.ValidationResult result = PlayerNameValidator.validate(value);
		assertFalse(result.valid());
		assertFalse(result.errorMessage().isBlank());
	}
}
