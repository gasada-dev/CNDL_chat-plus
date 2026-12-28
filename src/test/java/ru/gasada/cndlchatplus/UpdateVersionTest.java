package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

final class UpdateVersionTest {
	@ParameterizedTest
	@CsvSource({
			"0.4.4, 0.4.3, 1",
			"0.4.3, 0.4.3, 0",
			"0.4.3, 0.4.3.0, 0",
			"0.4.10, 0.4.9, 1",
			"release, 0.0.0, 0",
			"0.4.3-beta, 0.4.3, 0",
			"0.4.invalid, 0.4.0, 0",
			"999999999999999999999.0, 1.0, -1"
	})
	void comparesNumericParts(String left, String right, int expectedSign) {
		assertEquals(expectedSign, Integer.signum(UpdateVersion.compare(left, right)));
	}
}
