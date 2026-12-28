package ru.gasada.cndlchatplus;

record FriendsLayout(int x, int width, int height) {
	int footer() { return height - 40; }
	int left() { return x + 14; }
	int column() { return (width - 48) / 2; }
	int right() { return left() + column() + 20; }
	int start() { return 46; }
	int listTop() { return start() + 50; }
	int tabWidth() { return Math.min(108, width - 212); }
	int tabX() { return width < 570 ? x + 7 : x + 98; }
	int removeWidth() { return column() < 210 ? 20 : 60; }
	int stride() { return height < 300 ? 26 : 32; }
	int rows() { return Math.max(1, (footer() - 15 - listTop()) / stride()); }
	boolean spacious() { return height >= 360; }
	int actionY(int index) {
		return start() + (spacious() ? 60 : 27) + index * (spacious() ? 39 : 22);
	}
}
