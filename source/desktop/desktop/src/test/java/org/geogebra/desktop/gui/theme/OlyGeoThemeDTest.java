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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;

import javax.swing.JButton;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.UIManager;

import org.geogebra.desktop.gui.menubar.GeoGebraMenuBar;
import org.junit.jupiter.api.Test;

class OlyGeoThemeDTest {

	@Test
	void installConfiguresWarmPaperBurgundyUiDefaults() {
		OlyGeoThemeD.install();

		assertEquals(OlyGeoThemeD.CONTROL_ARC, UIManager.get("Button.arc"));
		assertEquals(OlyGeoThemeD.ACCENT, UIManager.get("Button.default.background"));
		assertEquals(OlyGeoThemeD.ACCENT_HOVER, UIManager.get("Button.default.focusedBackground"));
		assertEquals(OlyGeoThemeD.SURFACE_WHITE, UIManager.get("Button.default.focusedForeground"));
		assertEquals(OlyGeoThemeD.SURFACE_PAPER, UIManager.get("Panel.background"));
		assertEquals(OlyGeoThemeD.SURFACE_RAIL, UIManager.get("MenuBar.background"));
		assertEquals(OlyGeoThemeD.SURFACE_WHITE, UIManager.get("Button.background"));
		assertEquals(OlyGeoThemeD.SURFACE_HOVER, UIManager.get("Button.focusedBackground"));
		assertEquals(OlyGeoThemeD.BORDER_CONTROL, UIManager.get("Button.borderColor"));
		assertEquals(OlyGeoThemeD.INK_PRIMARY, UIManager.get("OptionPane.messageForeground"));
		assertNotEquals(OlyGeoThemeD.SURFACE_PAPER, UIManager.get("Button.background"));
		assertNotEquals(OlyGeoThemeD.SURFACE_RAIL, UIManager.get("Button.background"));
	}

	@Test
	void deriveUiFontKeepsMenuBarCompactAtLargeCanvasSizes() {
		Font baseLarge = new Font("SansSerif", Font.PLAIN, 16);
		Font compactMenu = OlyGeoThemeD.deriveUiFont(baseLarge, true);
		assertTrue(compactMenu.getSize2D() <= 13.0f);
		assertTrue(compactMenu.getSize2D() >= 12.0f);

		Font uiControl = OlyGeoThemeD.deriveUiFont(baseLarge, false);
		assertTrue(uiControl.getSize2D() <= 14.0f);
		assertTrue(uiControl.getSize2D() >= 12.0f);
	}

	@Test
	void setMenuFontRecursivePreservesCompactTopLevelMenuFont() {
		JMenuBar bar = new JMenuBar();
		JMenu topMenu = new JMenu("File");
		JMenuItem childItem = new JMenuItem("New");
		topMenu.add(childItem);
		bar.add(topMenu);

		Font base16 = new Font("SansSerif", Font.PLAIN, 16);
		GeoGebraMenuBar.setMenuFontRecursive(topMenu, base16);
		assertEquals(OlyGeoThemeD.deriveUiFont(base16, true).getSize2D(),
				topMenu.getFont().getSize2D(), 0.01f);
		assertEquals(OlyGeoThemeD.deriveUiFont(base16, false).getSize2D(),
				childItem.getFont().getSize2D(), 0.01f);

		Font base20 = new Font("SansSerif", Font.PLAIN, 20);
		GeoGebraMenuBar.setMenuFontRecursive(topMenu, base20);
		assertEquals(OlyGeoThemeD.deriveUiFont(base20, true).getSize2D(),
				topMenu.getFont().getSize2D(), 0.01f);
		assertEquals(OlyGeoThemeD.deriveUiFont(base20, false).getSize2D(),
				childItem.getFont().getSize2D(), 0.01f);
	}

	@Test
	void makeWhiteBackgroundTransparentClearsOuterBackgroundOnly() {
		BufferedImage src = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = src.createGraphics();
		try {
			g.setColor(Color.WHITE);
			g.fillRect(0, 0, 16, 16);
			g.setColor(Color.BLACK);
			g.drawRect(4, 4, 7, 7);
		} finally {
			g.dispose();
		}

		Image result = OlyGeoThemeD.makeWhiteBackgroundTransparent(src);
		assertTrue(result instanceof BufferedImage);
		BufferedImage argb = (BufferedImage) result;

		int outerAlpha = (argb.getRGB(0, 0) >>> 24) & 0xFF;
		int borderAlpha = (argb.getRGB(4, 4) >>> 24) & 0xFF;
		int interiorAlpha = (argb.getRGB(7, 7) >>> 24) & 0xFF;

		assertEquals(0, outerAlpha);
		assertEquals(255, borderAlpha);
		assertEquals(255, interiorAlpha);
	}

	@Test
	void buttonHelpersApplyTactileWarmBurgundyStyles() {
		JButton primary = new JButton("OK");
		OlyGeoThemeD.stylePrimaryButton(primary);
		assertEquals(OlyGeoThemeD.ACCENT, primary.getBackground());
		assertEquals(OlyGeoThemeD.SURFACE_WHITE, primary.getForeground());
		assertNotNull(primary.getClientProperty("FlatLaf.style"));

		JButton secondary = new JButton("Cancel");
		OlyGeoThemeD.styleSecondaryButton(secondary);
		assertEquals(OlyGeoThemeD.SURFACE_WHITE, secondary.getBackground());
		assertEquals(OlyGeoThemeD.INK_PRIMARY, secondary.getForeground());
		assertNotNull(secondary.getClientProperty("FlatLaf.style"));

		JButton toolbarBtn = new JButton();
		OlyGeoThemeD.styleToolbarIconButton(toolbarBtn);
		assertEquals(OlyGeoThemeD.SURFACE_WHITE, toolbarBtn.getBackground());
		assertTrue(toolbarBtn.isBorderPainted());
		assertTrue(toolbarBtn.isContentAreaFilled());
	}

	@Test
	void lerpColorBlendsAndClampsEndpointsSafely() {
		Color c0 = new Color(10, 20, 30, 40);
		Color c1 = new Color(110, 220, 130, 240);

		assertEquals(c0, OlyGeoThemeD.lerpColor(c0, c1, 0.0));
		assertEquals(c0, OlyGeoThemeD.lerpColor(c0, c1, -2.0));
		assertEquals(c1, OlyGeoThemeD.lerpColor(c0, c1, 1.0));
		assertEquals(c1, OlyGeoThemeD.lerpColor(c0, c1, 3.0));

		Color mid = OlyGeoThemeD.lerpColor(c0, c1, 0.5);
		assertEquals(60, mid.getRed());
		assertEquals(120, mid.getGreen());
		assertEquals(80, mid.getBlue());
		assertEquals(140, mid.getAlpha());

		assertEquals(c1, OlyGeoThemeD.lerpColor(null, c1, 0.5));
		assertEquals(c0, OlyGeoThemeD.lerpColor(c0, null, 0.5));
	}
}
