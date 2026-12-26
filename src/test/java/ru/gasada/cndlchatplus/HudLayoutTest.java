package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.junit.jupiter.api.Test;

final class HudLayoutTest {
	@Test
	void nativeLeftClickSelectsWithoutMovingAndDragKeepsTheGrabOffset() {
		var layout = HudLayout.DEFAULT;
		var element = HudLayout.Element.TELEPORT;
		var frame = layout.frame(320, 240, 104, 8, element.width, element.height);
		var left = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);
		var right = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT, 0);
		assertNull(layout.grab(element, frame, new MouseButtonEvent(114, 18, right)));
		assertNull(layout.grab(element, frame, new MouseButtonEvent(114, 30, left)));
		var drag = layout.grab(element, frame, new MouseButtonEvent(114, 18, left));
		assertNotNull(drag);
		assertEquals(layout, drag.moveTo(114, 18, 320, 240));
		var moved = drag.moveTo(60, 80, 320, 240).frame(320, 240, 104, 8, element.width, element.height);
		assertEquals(50, moved.x());
		assertEquals(70, moved.y());
	}

	@Test
	void movedAndScaledMarriageHitBoxFollowsTheVisibleCard() {
		var bounds = MarriageHud.bounds(480, 300, 88, 0, 0);
		var layout = new HudLayout(-1, -1, 150, 50).move(40, 35, 480, 300, bounds.width(), bounds.height());
		var frame = layout.frame(480, 300, bounds.x(), bounds.y(), bounds.width(), bounds.height());
		assertTrue(bounds.contains(frame.localX(40), frame.localY(35)));
		assertTrue(bounds.contains(frame.localX(189), frame.localY(79)));
		assertFalse(bounds.contains(frame.localX(190), frame.localY(80)));
		assertFalse(bounds.contains(frame.localX(bounds.x()), frame.localY(bounds.y())));
		assertEquals(0x7fabcdef, layout.tint(0xffabcdef));
	}

	@Test
	void dragClampsToScreenEdgesAndKeepsAnchorAfterResize() {
		var layout = new HudLayout(-1, -1, 200, 100).move(900, -20, 480, 300, 112, 20);
		var frame = layout.frame(320, 200, 104, 8, 112, 20);
		assertEquals(96, frame.x());
		assertEquals(0, frame.y());
		var defaults = HudLayout.DEFAULT.frame(320, 200, 104, 8, 112, 20);
		assertEquals(104, defaults.x());
		assertEquals(8, defaults.y());
	}
}
