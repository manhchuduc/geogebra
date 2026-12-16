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

package org.geogebra.desktop.gui.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.desktop.main.ScaledIcon;
import org.junit.jupiter.api.Test;

class OlyGeoIconsDTest {

	@Test
	void createModeIconRendersAllCore2DToolsAtExactHiDpiSizes() {
		int[] coreModes = {
			EuclidianConstants.MODE_MOVE,
			EuclidianConstants.MODE_POINT,
			EuclidianConstants.MODE_JOIN,
			EuclidianConstants.MODE_SEGMENT,
			EuclidianConstants.MODE_RAY,
			EuclidianConstants.MODE_ORTHOGONAL,
			EuclidianConstants.MODE_PARALLEL,
			EuclidianConstants.MODE_POLYGON,
			EuclidianConstants.MODE_REGULAR_POLYGON,
			EuclidianConstants.MODE_CIRCLE_TWO_POINTS,
			EuclidianConstants.MODE_CIRCLE_THREE_POINTS,
			EuclidianConstants.MODE_ELLIPSE_THREE_POINTS,
			EuclidianConstants.MODE_ANGLE,
			EuclidianConstants.MODE_MIRROR_AT_LINE,
			EuclidianConstants.MODE_SLIDER,
			EuclidianConstants.MODE_TRANSLATE_VIEW,
			EuclidianConstants.MODE_SHOW_HIDE_LABEL,
			EuclidianConstants.MODE_DELETE
		};
		double[] ratios = {1.0, 1.25, 1.5, 2.0};
		for (int mode : coreModes) {
			for (double ratio : ratios) {
				ScaledIcon icon = OlyGeoIconsD.createModeIcon(
						mode, 24, ratio, OlyGeoThemeD.INK_PRIMARY);
				assertNotNull(icon, "Missing vector icon for mode " + mode);
				assertEquals(24, icon.getIconWidth());
				assertEquals(24, icon.getIconHeight());
				assertTrue(hasNonTransparentPixels((BufferedImage) icon.getImage()));
			}
		}
	}

	@Test
	void createUiIconRendersEveryUiControlIconCleanly() {
		for (OlyGeoIconsD.UiIcon uiIcon : OlyGeoIconsD.UiIcon.values()) {
			ScaledIcon icon = OlyGeoIconsD.createUiIcon(
					uiIcon, 18, 1.25, OlyGeoThemeD.INK_PRIMARY);
			assertNotNull(icon, "Null icon for " + uiIcon);
			assertEquals(18, icon.getIconWidth());
			assertEquals(18, icon.getIconHeight());
			assertTrue(hasNonTransparentPixels((BufferedImage) icon.getImage()),
					"Blank icon image for " + uiIcon);
		}
	}

	private static boolean hasNonTransparentPixels(BufferedImage img) {
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				if (((img.getRGB(x, y) >>> 24) & 0xFF) > 0) {
					return true;
				}
			}
		}
		return false;
	}
}
