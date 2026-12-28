package ru.gasada.cndlchatplus;

import java.util.ArrayList;
import java.util.List;

record PlayerProfileRow(String section, String label, String value) {
	static List<PlayerProfileRow> collect(PlayerInfoProfile profile, PlayerLookupData lookup) {
		List<PlayerProfileRow> rows = new ArrayList<>();
		if (profile != null) {
			add(rows, "Профиль", "Регистрация", profile.registrationDate());
			add(rows, "Профиль", "Последний вход", profile.lastLogin());
			add(rows, "Профиль", "О себе", profile.about());
			add(rows, "Профиль", "Город", profile.city());
			var clan = profile.clan();
			if (clan != null) {
				if (clan.inClan()) {
					String name = (clean(clan.tag()) + " " + clean(clan.name())).strip();
					if (name.isEmpty()) add(rows, "Клан", "Статус", "Состоит в клане");
					else add(rows, "Клан", "Название", name);
					add(rows, "Клан", "Лидер", clan.leaderName());
					add(rows, "Клан", "Роль", clean(clan.rank()).isEmpty() && clan.playerIsLeader() ? "Лидер" : clan.rank());
				} else {
					add(rows, "Клан", "Статус", "Не состоит в клане");
				}
			}
			var marriage = profile.marriage();
			if (marriage != null) {
				if (marriage.married()) {
					if (clean(marriage.partner()).isEmpty()) add(rows, "Брак", "Статус", "В браке");
					else add(rows, "Брак", "Партнёр", marriage.partner());
					add(rows, "Брак", "Дата свадьбы", marriage.date());
					add(rows, "Брак", "Фамилия", marriage.surname());
				} else {
					add(rows, "Брак", "Статус", "Не в браке");
				}
			}
			add(rows, "Контакты", "Telegram", profile.telegram());
			add(rows, "Контакты", "VK", profile.vk());
			add(rows, "Контакты", "Сайт", profile.website());
			for (var building : profile.buildings()) {
				String rating = clean(building.rating());
				add(rows, "Постройки", rating.isEmpty() ? "Название" : "Рейтинг " + rating, building.title());
			}
		}
		if (lookup != null) {
			add(rows, "Данные сервера", "Последний визит", lookup.lastSeen());
			lookup.fields().forEach((label, value) -> add(rows, "Данные сервера", label, value));
		}
		return List.copyOf(rows);
	}

	private static void add(List<PlayerProfileRow> rows, String section, String label, String value) {
		String content = clean(value);
		if (!content.isEmpty()) rows.add(new PlayerProfileRow(section, clean(label), content));
	}

	private static String clean(String text) {
		return ChatMessageTextSanitizer.stripDisplayFormatting(text).strip();
	}
}
