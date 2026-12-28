package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

final class PlayerProfileRowTest {
	@Test
	void lookupWithoutProfileKeepsServerOrderAndOmitsEmptyValues() {
		var fields = new LinkedHashMap<String, String>();
		fields.put("§bРанг", "§aИгрок");
		fields.put("Город", " §r ");
		fields.put("Баллы", "0");
		var rows = PlayerProfileRow.collect(null, new PlayerLookupData("Вчера", fields));
		assertEquals(List.of("Вчера", "Игрок", "0"), rows.stream().map(PlayerProfileRow::value).toList());
		assertEquals("Ранг", rows.get(1).label());
	}

	@Test
	void hidesObsoleteRelationDetailsAndKeepsBuildingsBeyondFirstSix() {
		var buildings = IntStream.rangeClosed(1, 9)
				.mapToObj(i -> new PlayerInfoProfile.Building("Дом " + i, null)).toList();
		var profile = new PlayerInfoProfile("Alex", null, null, null, null, null, null, null,
				new PlayerInfoProfile.Clan("OLD", "Old", "Bob", true, "Owner", false),
				new PlayerInfoProfile.Marriage("Alice", "2020", "Old", false), buildings);
		var rows = PlayerProfileRow.collect(profile, null);
		assertEquals(2 + buildings.size(), rows.size());
		assertTrue(rows.stream().noneMatch(row -> row.value().contains("Old") || row.value().contains("Alice")));
		assertEquals("Дом 9", rows.getLast().value());
	}
}
