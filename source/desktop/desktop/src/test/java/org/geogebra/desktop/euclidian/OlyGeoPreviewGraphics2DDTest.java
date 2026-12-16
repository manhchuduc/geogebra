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

package org.geogebra.desktop.euclidian;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import org.geogebra.common.awt.GColor;
import org.geogebra.desktop.awt.GBasicStrokeD;
import org.junit.jupiter.api.Test;

class OlyGeoPreviewGraphics2DDTest {

	@Test
	void lockedBaseColorIgnoresDrawableOverridesAndPreservesDashedStroke() {
		BufferedImage img = new BufferedImage(80, 64, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = img.createGraphics();
		try {
			Color base = new Color(0x1C, 0x1C, 0x1F);
			OlyGeoPreviewGraphics2DD wrapper = new OlyGeoPreviewGraphics2DD(g2, base, 1.0);
			wrapper.setColor(GColor.RED);
			wrapper.setPaint(GColor.BLUE);
			wrapper.setStroke(new GBasicStrokeD(new BasicStroke(5f)));
			wrapper.drawLine(4, 32, 74, 32);

			assertEquals(OlyGeoPreviewGraphics2DD.PREVIEW_STROKE, g2.getStroke());
			Color actual = assertInstanceOf(Color.class, g2.getPaint());
			assertEquals(0x1C, actual.getRed());
			assertEquals(0x1C, actual.getGreen());
			assertEquals(0x1F, actual.getBlue());
			assertEquals(170, actual.getAlpha());

			Color drawnPixel = new Color(img.getRGB(6, 32), true);
			assertTrue(drawnPixel.getAlpha() >= 80);
			assertEquals(0, new Color(img.getRGB(11, 32), true).getAlpha());
		} finally {
			g2.dispose();
		}
	}

	@Test
	void nullBaseColorAdoptsDrawablePaintAndColorWithDashedStroke() {
		BufferedImage img = new BufferedImage(80, 64, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = img.createGraphics();
		try {
			OlyGeoPreviewGraphics2DD wrapper = new OlyGeoPreviewGraphics2DD(g2, null, 1.0);
			wrapper.setPaint(GColor.newColor(0x2E, 0x7D, 0x32));
			wrapper.drawLine(4, 24, 74, 24);

			assertEquals(OlyGeoPreviewGraphics2DD.PREVIEW_STROKE, g2.getStroke());
			Color afterPaint = assertInstanceOf(Color.class, g2.getPaint());
			assertEquals(0x2E, afterPaint.getRed());
			assertEquals(0x7D, afterPaint.getGreen());
			assertEquals(0x32, afterPaint.getBlue());
			assertEquals(170, afterPaint.getAlpha());

			wrapper.setColor(GColor.newColor(0x15, 0x65, 0xC0));
			wrapper.drawLine(4, 40, 74, 40);
			Color afterColor = assertInstanceOf(Color.class, g2.getPaint());
			assertEquals(0x15, afterColor.getRed());
			assertEquals(0x65, afterColor.getGreen());
			assertEquals(0xC0, afterColor.getBlue());
			assertEquals(170, afterColor.getAlpha());
		} finally {
			g2.dispose();
		}
	}
}
