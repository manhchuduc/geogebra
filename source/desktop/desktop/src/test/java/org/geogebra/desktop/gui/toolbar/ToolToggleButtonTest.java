/*
 * GeoGebra - Dynamic Mathematics for Everyone
 * Copyright (c) GeoGebra GmbH, Altenbergerstr. 69, 4040 Linz, Austria
 * https://www.geogebra.org
 *
 * This file is licensed by GeoGebra GmbH under the EUPL 1.2 licence and
 * may be used under the EUPL 1.2 in compatible projects (see Article 5
 * and the Appendix of EUPL 1.2 for details).
 * You may obtain a copy of the licence at:
 * https://interoperable-europe.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Note: The overall GeoGebra software package is free to use for
 * non-commercial purposes only.
 * See https://www.geogebra.org/license for full licensing details
 */

package org.geogebra.desktop.gui.toolbar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ToolToggleButtonTest {

	@Test
	void bottomThirdHitZoneMatches48PxSquareButton() {
		assertEquals(31, ToolToggleButton.getPopupZoneTopY(48));
		assertFalse(ToolToggleButton.isInPopupZone(0, 48));
		assertFalse(ToolToggleButton.isInPopupZone(30, 48));
		assertTrue(ToolToggleButton.isInPopupZone(31, 48));
		assertTrue(ToolToggleButton.isInPopupZone(47, 48));
		assertFalse(ToolToggleButton.isInPopupZone(48, 48));
	}

	@Test
	void bottomThirdHitZoneScalesAcrossLargerSquareSizes() {
		assertEquals(34, ToolToggleButton.getPopupZoneTopY(52));
		assertFalse(ToolToggleButton.isInPopupZone(33, 52));
		assertTrue(ToolToggleButton.isInPopupZone(34, 52));
		assertTrue(ToolToggleButton.isInPopupZone(51, 52));

		assertEquals(36, ToolToggleButton.getPopupZoneTopY(56));
		assertFalse(ToolToggleButton.isInPopupZone(35, 56));
		assertTrue(ToolToggleButton.isInPopupZone(36, 56));
		assertTrue(ToolToggleButton.isInPopupZone(55, 56));
	}
}
