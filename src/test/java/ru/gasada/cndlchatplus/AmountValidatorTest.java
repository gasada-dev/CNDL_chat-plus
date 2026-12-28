package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

final class AmountValidatorTest {
	@ParameterizedTest
	@CsvSource({"10, 10", "10.25, 10.25", "0.01, 0.01", "'  0010,50  ', 0010.50",
			"1234567890123456, 1234567890123456"})
	void normalizesPositiveAmounts(String input, String expected) {
		AmountValidator.AmountValidationResult result = AmountValidator.validate(input);
		assertTrue(result.valid());
		assertEquals(expected, result.normalizedAmount());
		assertTrue(result.errorMessage().isEmpty());
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {
			"0", "0.00", "00,00", "-1", "+1",
			"1.234", "1.", ".5", "1e3", "NaN", "Infinity",
			"1 000", "10 .25", "12345678901234567", "   ", "１２", "1\n2"
	})
	void rejectsInvalidAmounts(String input) {
		AmountValidator.AmountValidationResult result = AmountValidator.validate(input);
		assertFalse(result.valid());
		assertNull(result.normalizedAmount());
		assertFalse(result.errorMessage().isBlank());
	}
}
