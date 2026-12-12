package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

final class CalculatorTest {
	@Test
	void acceptsKeyboardAndButtonExpressions() {
		assertEquals("14", Calculator.evaluate(" 2 + 3 * 4 "));
		assertEquals("2.5", Calculator.evaluate("(2 + 3) × 1,5 ÷ 3"));
		assertEquals("0.3", Calculator.evaluate("0.1 + 0,2"));
		assertEquals("30", Calculator.evaluate("200 × 15%"));
		assertEquals("1", Calculator.evaluate("√(9 + 7) − sqrt(9)"));
		assertEquals("1", Calculator.evaluate("pi / π"));
	}

	@Test
	void powersBindBeforeSignAndAssociateToTheRight() {
		assertEquals("-4", Calculator.evaluate("-2^2"));
		assertEquals("512", Calculator.evaluate("2^3^2"));
		assertEquals("0.25", Calculator.evaluate("(-2)^-2"));
	}

	@Test
	void rejectsMalformedOrUnboundedCalculations() {
		for (String expression : new String[] {"", "1 +", "2..1", "1 2", "(1", "1)", "1/0",
				"√(-1)", "2^0.5", "2^1000", "9^999", "0^-1", "(".repeat(300)}) {
			assertThrows(IllegalArgumentException.class, () -> Calculator.evaluate(expression), expression);
		}
	}
}
