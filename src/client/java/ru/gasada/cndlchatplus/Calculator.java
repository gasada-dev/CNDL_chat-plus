package ru.gasada.cndlchatplus;

import java.math.BigDecimal;
import java.math.MathContext;

final class Calculator {
	static final int MAX_LENGTH = 256;
	private static final MathContext PRECISION = MathContext.DECIMAL128;
	private static final String INVALID = "Проверьте выражение";
	private final String input;
	private int position;

	private Calculator(String expression) {
		input = expression.replace(',', '.').replace('×', '*').replace('÷', '/').replace('−', '-');
	}

	static String evaluate(String expression) {
		if (expression.length() > MAX_LENGTH) throw new IllegalArgumentException("Слишком длинное выражение");
		Calculator parser = new Calculator(expression);
		BigDecimal result = parser.sum().stripTrailingZeros();
		if (parser.position != expression.length()) throw new IllegalArgumentException(INVALID);
		String value = result.toPlainString();
		if (value.length() > MAX_LENGTH) throw new IllegalArgumentException("Результат слишком длинный");
		return value;
	}

	private boolean take(char symbol) {
		while (position < input.length() && Character.isWhitespace(input.charAt(position))) position++;
		if (position == input.length() || input.charAt(position) != symbol) return false;
		position++;
		return true;
	}

	private BigDecimal sum() {
		BigDecimal value = product();
		while (true) {
			if (take('+')) value = value.add(product(), PRECISION);
			else if (take('-')) value = value.subtract(product(), PRECISION);
			else return value;
		}
	}

	private BigDecimal product() {
		BigDecimal value = unary();
		while (true) {
			if (take('*')) {
				value = value.multiply(unary(), PRECISION);
			} else if (take('/')) {
				BigDecimal divisor = unary();
				if (divisor.signum() == 0) throw new IllegalArgumentException("Деление на ноль");
				value = value.divide(divisor, PRECISION);
			} else {
				return value;
			}
		}
	}

	private BigDecimal unary() {
		if (take('-')) return unary().negate();
		if (take('+')) return unary();
		BigDecimal value = primary();
		while (take('%')) value = value.movePointLeft(2);
		if (take('^')) {
			BigDecimal exponent = unary().stripTrailingZeros();
			if (exponent.scale() > 0 || exponent.abs().compareTo(BigDecimal.valueOf(999)) > 0) {
				throw new IllegalArgumentException("Степень от −999 до 999, целая");
			}
			if (value.signum() == 0 && exponent.signum() < 0) throw new IllegalArgumentException("Деление на ноль");
			value = value.pow(exponent.intValue(), PRECISION);
			if (Math.abs(value.scale()) > MAX_LENGTH) throw new IllegalArgumentException("Слишком большая степень");
		}
		return value;
	}

	private BigDecimal primary() {
		if (take('(')) {
			BigDecimal value = sum();
			if (!take(')')) throw new IllegalArgumentException("Не хватает скобки )");
			return value;
		}
		if (take('√') || takeName("sqrt")) {
			BigDecimal value = primary();
			if (value.signum() < 0) throw new IllegalArgumentException("Корень из отрицательного числа");
			return value.sqrt(PRECISION);
		}
		if (take('π') || takeName("pi")) return BigDecimal.valueOf(Math.PI);
		int start = position;
		while (position < input.length()) {
			char symbol = input.charAt(position);
			if (symbol != '.' && (symbol < '0' || symbol > '9')) break;
			position++;
		}
		try {
			return new BigDecimal(input.substring(start, position));
		} catch (NumberFormatException invalid) {
			throw new IllegalArgumentException(INVALID, invalid);
		}
	}

	private boolean takeName(String name) {
		if (!input.startsWith(name, position)) return false;
		position += name.length();
		return true;
	}
}
