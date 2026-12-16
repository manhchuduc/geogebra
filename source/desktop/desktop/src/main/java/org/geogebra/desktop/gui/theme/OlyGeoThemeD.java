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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.UIManager;
import javax.swing.border.Border;

/**
 * Centralized palette, card painters, typography helpers, and FlatLaf UI
 * defaults inspired by olyGeo's warm editorial paper + burgundy aesthetic.
 */
public final class OlyGeoThemeD {

	public static final Color SURFACE_WHITE = new Color(0xFF, 0xFF, 0xFF);
	public static final Color SURFACE_PAPER = new Color(0xFD, 0xFB, 0xF6);
	public static final Color SURFACE_RAIL = new Color(0xF1, 0xEE, 0xE5);
	public static final Color SURFACE_SUBTLE = SURFACE_RAIL;
	public static final Color SURFACE_HOVER = new Color(0xEF, 0xE8, 0xDC);
	public static final Color SURFACE_PRESSED = new Color(0xE4, 0xDA, 0xCB);
	public static final Color SURFACE_DISABLED = new Color(0xF6, 0xF2, 0xEA);
	public static final Color SURFACE_ACTIVE = new Color(0xF3, 0xE6, 0xE3);
	public static final Color SURFACE_SELECTION = new Color(0xF1, 0xE6, 0xE2);

	public static final Color BORDER_SUBTLE = new Color(0xDE, 0xD8, 0xCB);
	public static final Color BORDER_CONTROL = new Color(0xCB, 0xC2, 0xB1);
	public static final Color BORDER_TOOL_IDLE = new Color(0xE4, 0xDD, 0xD0);
	public static final Color BORDER_ACTIVE = new Color(0xC7, 0x9E, 0xA2);
	public static final Color BORDER_INPUT = new Color(0xCC, 0xC4, 0xB4);
	public static final Color DIVIDER_SOFT = new Color(0xE6, 0xE0, 0xD4);

	public static final Color INK_PRIMARY = new Color(0x27, 0x24, 0x1F);
	public static final Color INK_TEXT = new Color(0x33, 0x2F, 0x29);
	public static final Color INK_MUTED = new Color(0x64, 0x5D, 0x51);
	public static final Color INK_DISABLED = new Color(0xAC, 0xA4, 0x96);

	public static final Color ACCENT = new Color(0x83, 0x2E, 0x37);
	public static final Color ACCENT_HOVER = new Color(0x6B, 0x23, 0x2C);
	public static final Color ACCENT_PRESSED = new Color(0x56, 0x1B, 0x22);
	public static final Color INK_PRIMARY_HOVER = ACCENT_HOVER;
	public static final Color FAB_DARK = new Color(0x22, 0x20, 0x1C);

	public static final int CONTROL_ARC = 8;
	public static final int POPUP_ARC = 10;

	private static final String FONT_SAMPLE_VIET =
			"Ho so Chinh sua Hien thi Hồ sơ Chỉnh sửa Hiển thị ệả";
	private static final String[] UI_FONT_CANDIDATES = {
		"Segoe UI",
		"SF Pro Text",
		"Helvetica Neue",
		"Inter",
		"Noto Sans",
		"Ubuntu",
		"DejaVu Sans",
		Font.SANS_SERIF
	};

	private static String cachedUiFontFamily;

	private static final Map<Image, Image> TRANSPARENT_ICON_CACHE =
			Collections.synchronizedMap(new WeakHashMap<>());

	private OlyGeoThemeD() {
	}

	/**
	 * Applies olyGeo warm paper and burgundy defaults to FlatLaf / Swing UIManager.
	 */
	public static void install() {
		UIManager.put("Button.arc", CONTROL_ARC);
		UIManager.put("Component.arc", CONTROL_ARC);
		UIManager.put("TextComponent.arc", CONTROL_ARC);
		UIManager.put("PopupMenu.borderCornerRadius", POPUP_ARC);

		UIManager.put("Component.focusWidth", 1);
		UIManager.put("Component.innerFocusWidth", 0);
		UIManager.put("Component.focusColor", new Color(0x83, 0x2E, 0x37, 50));
		UIManager.put("Component.focusedBorderColor", ACCENT);
		UIManager.put("Component.borderColor", BORDER_CONTROL);
		UIManager.put("Component.accentColor", ACCENT);

		UIManager.put("TitlePane.background", SURFACE_RAIL);
		UIManager.put("TitlePane.inactiveBackground", SURFACE_PAPER);
		UIManager.put("TitlePane.foreground", INK_PRIMARY);
		UIManager.put("TitlePane.borderColor", BORDER_SUBTLE);

		UIManager.put("Button.default.background", ACCENT);
		UIManager.put("Button.default.foreground", SURFACE_WHITE);
		UIManager.put("Button.default.focusedBackground", ACCENT_HOVER);
		UIManager.put("Button.default.focusedForeground", SURFACE_WHITE);
		UIManager.put("Button.default.hoverBackground", ACCENT_HOVER);
		UIManager.put("Button.default.hoverForeground", SURFACE_WHITE);
		UIManager.put("Button.default.pressedBackground", ACCENT_PRESSED);
		UIManager.put("Button.default.pressedForeground", SURFACE_WHITE);
		UIManager.put("Button.default.borderColor", ACCENT);
		UIManager.put("Button.default.hoverBorderColor", ACCENT_HOVER);
		UIManager.put("Button.default.pressedBorderColor", ACCENT_PRESSED);
		UIManager.put("Button.default.focusedBorderColor", ACCENT_PRESSED);
		UIManager.put("Button.default.focusColor", new Color(0x83, 0x2E, 0x37, 64));
		UIManager.put("Button.default.borderWidth", 1);

		UIManager.put("Button.background", SURFACE_WHITE);
		UIManager.put("Button.foreground", INK_PRIMARY);
		UIManager.put("Button.focusedBackground", SURFACE_HOVER);
		UIManager.put("Button.focusedForeground", INK_PRIMARY);
		UIManager.put("Button.hoverBackground", SURFACE_HOVER);
		UIManager.put("Button.pressedBackground", SURFACE_PRESSED);
		UIManager.put("Button.disabledBackground", SURFACE_DISABLED);
		UIManager.put("Button.disabledText", INK_DISABLED);
		UIManager.put("Button.borderColor", BORDER_CONTROL);
		UIManager.put("Button.hoverBorderColor", INK_MUTED);
		UIManager.put("Button.focusedBorderColor", ACCENT);
		UIManager.put("Button.disabledBorderColor", BORDER_TOOL_IDLE);

		UIManager.put("ToggleButton.background", SURFACE_WHITE);
		UIManager.put("ToggleButton.foreground", INK_PRIMARY);
		UIManager.put("ToggleButton.selectedBackground", SURFACE_ACTIVE);
		UIManager.put("ToggleButton.selectedForeground", ACCENT);
		UIManager.put("ToggleButton.hoverBackground", SURFACE_HOVER);
		UIManager.put("ToggleButton.borderColor", BORDER_CONTROL);

		UIManager.put("Panel.background", SURFACE_PAPER);
		UIManager.put("OptionPane.background", SURFACE_PAPER);
		UIManager.put("OptionPane.messageForeground", INK_PRIMARY);
		UIManager.put("ScrollPane.background", SURFACE_PAPER);
		UIManager.put("Viewport.background", SURFACE_PAPER);
		UIManager.put("ToolBar.background", SURFACE_PAPER);
		UIManager.put("ToolBar.hoverBackground", SURFACE_HOVER);
		UIManager.put("ToolBar.pressedBackground", SURFACE_PRESSED);

		UIManager.put("MenuBar.background", SURFACE_RAIL);
		UIManager.put("MenuBar.foreground", INK_PRIMARY);
		UIManager.put("MenuBar.borderColor", BORDER_SUBTLE);
		UIManager.put("MenuBar.hoverBackground", SURFACE_HOVER);
		UIManager.put("MenuBar.selectionBackground", SURFACE_SELECTION);
		UIManager.put("MenuBar.selectionForeground", ACCENT);

		UIManager.put("PopupMenu.background", SURFACE_WHITE);
		UIManager.put("PopupMenu.borderColor", BORDER_CONTROL);
		UIManager.put("PopupMenu.borderInsets", new Insets(5, 5, 5, 5));

		UIManager.put("MenuItem.background", SURFACE_WHITE);
		UIManager.put("MenuItem.foreground", INK_TEXT);
		UIManager.put("MenuItem.selectionBackground", SURFACE_HOVER);
		UIManager.put("MenuItem.selectionForeground", INK_PRIMARY);
		UIManager.put("MenuItem.borderInsets", new Insets(6, 10, 6, 12));

		UIManager.put("Menu.background", SURFACE_RAIL);
		UIManager.put("Menu.foreground", INK_PRIMARY);
		UIManager.put("Menu.selectionBackground", SURFACE_HOVER);
		UIManager.put("Menu.selectionForeground", ACCENT);

		UIManager.put("ComboBox.background", SURFACE_WHITE);
		UIManager.put("ComboBox.foreground", INK_PRIMARY);
		UIManager.put("ComboBox.buttonBackground", SURFACE_PAPER);
		UIManager.put("ComboBox.borderColor", BORDER_INPUT);
		UIManager.put("ComboBox.selectionBackground", SURFACE_SELECTION);
		UIManager.put("ComboBox.selectionForeground", ACCENT);

		UIManager.put("CheckBox.icon.focusedBackground", SURFACE_HOVER);
		UIManager.put("CheckBox.icon.focusedBorderColor", ACCENT);
		UIManager.put("CheckBox.icon.selectedBackground", ACCENT);
		UIManager.put("CheckBox.icon.selectedBorderColor", ACCENT);
		UIManager.put("CheckBox.icon.selectedFocusedBackground", ACCENT_HOVER);
		UIManager.put("CheckBox.icon.selectedFocusedBorderColor", ACCENT_PRESSED);
		UIManager.put("CheckBox.icon.checkmarkColor", SURFACE_WHITE);
		UIManager.put("CheckBox.icon.borderColor", BORDER_CONTROL);

		UIManager.put("RadioButton.icon.selectedBackground", ACCENT);
		UIManager.put("RadioButton.icon.selectedBorderColor", ACCENT);
		UIManager.put("RadioButton.icon.centerColor", SURFACE_WHITE);

		UIManager.put("Slider.thumbColor", ACCENT);
		UIManager.put("Slider.trackValueColor", ACCENT);
		UIManager.put("Slider.trackColor", BORDER_SUBTLE);
		UIManager.put("Slider.focusedColor", new Color(0x83, 0x2E, 0x37, 50));

		UIManager.put("TabbedPane.background", SURFACE_PAPER);
		UIManager.put("TabbedPane.underlineColor", ACCENT);
		UIManager.put("TabbedPane.selectedForeground", ACCENT);
		UIManager.put("TabbedPane.hoverColor", SURFACE_HOVER);
		UIManager.put("TabbedPane.focusColor", SURFACE_ACTIVE);
		UIManager.put("TabbedPane.contentAreaColor", BORDER_SUBTLE);

		UIManager.put("TextField.background", SURFACE_WHITE);
		UIManager.put("TextField.foreground", INK_PRIMARY);
		UIManager.put("TextField.caretForeground", ACCENT);

		UIManager.put("Tree.background", SURFACE_PAPER);
		UIManager.put("Tree.selectionBackground", SURFACE_SELECTION);
		UIManager.put("Tree.selectionForeground", INK_PRIMARY);
		UIManager.put("Tree.selectionBorderColor", BORDER_ACTIVE);

		UIManager.put("List.selectionBackground", SURFACE_SELECTION);
		UIManager.put("List.selectionForeground", INK_PRIMARY);

		UIManager.put("SplitPane.background", BORDER_SUBTLE);
		UIManager.put("SplitPaneDivider.draggingColor", INK_MUTED);

		UIManager.put("ScrollBar.width", 10);
		UIManager.put("ScrollBar.thumbArc", 999);
		UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
		UIManager.put("ScrollBar.track", SURFACE_PAPER);
		UIManager.put("ScrollBar.thumb", new Color(0xC9, 0xC1, 0xB3));
		UIManager.put("ScrollBar.hoverThumbColor", new Color(0xA8, 0x9E, 0x8E));

		UIManager.put("ToolTip.background", SURFACE_PAPER);
		UIManager.put("ToolTip.foreground", INK_PRIMARY);
		UIManager.put("ToolTip.border", BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(BORDER_CONTROL, 1),
				BorderFactory.createEmptyBorder(5, 9, 5, 9)));

		UIManager.put("Table.showHorizontalLines", true);
		UIManager.put("Table.showVerticalLines", true);
		UIManager.put("Table.intercellSpacing", new Dimension(1, 1));
	}

	/**
	 * Resolves the cleanest cross-platform UI font family installed on this OS
	 * capable of rendering Vietnamese and European UI labels.
	 *
	 * @return font family name
	 */
	public static synchronized String getPreferredUiFontFamily() {
		if (cachedUiFontFamily != null) {
			return cachedUiFontFamily;
		}
		Set<String> available = new HashSet<>();
		try {
			String[] names = GraphicsEnvironment
					.getLocalGraphicsEnvironment()
					.getAvailableFontFamilyNames();
			Collections.addAll(available, names);
		} catch (Exception ignored) {
			// Fall back to standard logical font in constrained headless environments.
		}

		for (String candidate : UI_FONT_CANDIDATES) {
			if (!available.isEmpty()
					&& !Font.SANS_SERIF.equals(candidate)
					&& !available.contains(candidate)) {
				continue;
			}
			Font testFont = new Font(candidate, Font.PLAIN, 13);
			if (testFont.canDisplayUpTo(FONT_SAMPLE_VIET) == -1) {
				cachedUiFontFamily = candidate;
				return cachedUiFontFamily;
			}
		}

		cachedUiFontFamily = Font.SANS_SERIF;
		return cachedUiFontFamily;
	}

	/**
	 * Derives a compact, crisp UI chrome font without affecting canvas label sizes.
	 *
	 * @param baseFont base GeoGebra UI font
	 * @param compactMenuBar true for top menu bar items
	 * @return derived UI font
	 */
	public static Font deriveUiFont(Font baseFont, boolean compactMenuBar) {
		int style = baseFont != null ? baseFont.getStyle() : Font.PLAIN;
		float baseSize = baseFont != null ? baseFont.getSize2D() : 12f;
		float targetSize;
		if (compactMenuBar) {
			if (baseSize <= 20f) {
				targetSize = Math.min(13f, Math.max(12f, baseSize));
			} else {
				targetSize = Math.min(20f, 13f + (baseSize - 20f) * 0.45f);
			}
		} else {
			if (baseSize <= 20f) {
				targetSize = Math.min(14f, Math.max(12f, baseSize));
			} else {
				targetSize = Math.min(20f, 14f + (baseSize - 20f) * 0.45f);
			}
		}
		Font derived = new Font(getPreferredUiFontFamily(), style, Math.round(targetSize))
				.deriveFont(targetSize);
		if (baseFont != null && baseFont.canDisplayUpTo(FONT_SAMPLE_VIET) == -1
				&& derived.canDisplayUpTo(FONT_SAMPLE_VIET) != -1) {
			return baseFont.deriveFont(targetSize);
		}
		return derived;
	}

	/**
	 * Styles a primary action button in olyGeo burgundy (#832E37) with white label.
	 *
	 * @param button button to style
	 */
	public static void stylePrimaryButton(AbstractButton button) {
		if (button == null) {
			return;
		}
		button.setBackground(ACCENT);
		button.setForeground(SURFACE_WHITE);
		button.setFocusPainted(false);
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.putClientProperty("FlatLaf.style",
				"background: #832e37; foreground: #ffffff; "
						+ "focusedBackground: #6b232c; focusedForeground: #ffffff; "
						+ "hoverBackground: #6b232c; hoverForeground: #ffffff; "
						+ "pressedBackground: #561b22; pressedForeground: #ffffff; "
						+ "borderColor: #832e37; focusedBorderColor: #561b22; "
						+ "focusColor: #832e3740; arc: 8");
	}

	/**
	 * Styles a secondary action button with white background and crisp visible border.
	 *
	 * @param button button to style
	 */
	public static void styleSecondaryButton(AbstractButton button) {
		if (button == null) {
			return;
		}
		button.setBackground(SURFACE_WHITE);
		button.setForeground(INK_PRIMARY);
		button.setFocusPainted(false);
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.putClientProperty("FlatLaf.style",
				"background: #ffffff; foreground: #27241f; "
						+ "focusedBackground: #efe8dc; focusedForeground: #27241f; "
						+ "hoverBackground: #efe8dc; pressedBackground: #e4dacb; "
						+ "borderColor: #cbc2b1; hoverBorderColor: #645d51; "
						+ "focusedBorderColor: #832e37; arc: 8");
	}

	/**
	 * Configures a utility/toolbar icon button as a crisp tactile white card with
	 * subtle border and warm hover feedback.
	 *
	 * @param button icon button
	 */
	public static void styleToolbarIconButton(JButton button) {
		if (button == null) {
			return;
		}
		button.setFocusPainted(false);
		button.setBorderPainted(true);
		button.setContentAreaFilled(true);
		button.setRolloverEnabled(true);
		button.setBackground(SURFACE_WHITE);
		button.setForeground(INK_PRIMARY);
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.putClientProperty("JButton.buttonType", null);
		button.putClientProperty("FlatLaf.style",
				"arc: 8; background: #ffffff; hoverBackground: #efe8dc; "
						+ "pressedBackground: #e4dacb; disabledBackground: #f6f2ea; "
						+ "borderColor: #cbc2b1; hoverBorderColor: #645d51; "
						+ "disabledBorderColor: #e4ddd0");
	}

	/**
	 * Configures a compact icon button inside a dock panel header bar.
	 *
	 * @param button header icon button
	 */
	public static void styleDockHeaderButton(JButton button) {
		if (button == null) {
			return;
		}
		button.setFocusPainted(false);
		button.setBorderPainted(false);
		button.setContentAreaFilled(true);
		button.setOpaque(false);
		button.setRolloverEnabled(true);
		button.setBackground(SURFACE_RAIL);
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.putClientProperty("FlatLaf.style",
				"arc: 6; background: #f1eee5; hoverBackground: #e4dacb; "
						+ "pressedBackground: #d8cdbc");
	}

	/**
	 * Paints a crisp tactile card background behind icon/toggle/popup buttons so
	 * controls never blend into warm-paper or light-gray surfaces.
	 *
	 * @param g graphics context
	 * @param button target button
	 * @param selected whether toggle state is selected
	 * @param popupOpen whether popup menu is currently open
	 * @param arc corner arc radius
	 */
	public static void paintCardButtonBackground(
			Graphics g, AbstractButton button, boolean selected, boolean popupOpen, int arc) {
		paintCardButtonBackground(g, button, selected, popupOpen, arc, 2, 1);
	}

	/**
	 * Paints a crisp tactile card background with custom horizontal/vertical inset.
	 *
	 * @param g graphics context
	 * @param button target button
	 * @param selected whether toggle state is selected
	 * @param popupOpen whether popup menu is currently open
	 * @param arc corner arc radius
	 * @param insetX horizontal margin
	 * @param insetY vertical margin
	 */
	public static void paintCardButtonBackground(
			Graphics g,
			AbstractButton button,
			boolean selected,
			boolean popupOpen,
			int arc,
			int insetX,
			int insetY) {
		int w = button.getWidth();
		int h = button.getHeight();
		double bw = w - insetX * 2.0;
		double bh = h - insetY * 2.0;
		if (bw <= 2 || bh <= 2) {
			return;
		}

		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(
					RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(
					RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

			boolean enabled = button.isEnabled();
			boolean pressed = enabled && button.getModel().isPressed();
			boolean rollover = enabled && (button.getModel().isRollover() || popupOpen);

			Color fill;
			Color border;
			float strokeWidth = 1f;
			if (!enabled) {
				fill = SURFACE_DISABLED;
				border = BORDER_TOOL_IDLE;
			} else if (selected) {
				fill = pressed ? SURFACE_PRESSED : SURFACE_ACTIVE;
				border = ACCENT;
				strokeWidth = 1.25f;
			} else if (pressed) {
				fill = SURFACE_PRESSED;
				border = INK_MUTED;
			} else if (rollover) {
				fill = SURFACE_HOVER;
				border = popupOpen ? ACCENT : INK_MUTED;
			} else {
				fill = SURFACE_WHITE;
				border = BORDER_CONTROL;
			}

			RoundRectangle2D.Double card = new RoundRectangle2D.Double(
					insetX, insetY, bw, bh, arc, arc);
			g2.setColor(fill);
			g2.fill(card);

			RoundRectangle2D.Double outline = new RoundRectangle2D.Double(
					insetX + 0.5, insetY + 0.5, bw - 1.0, bh - 1.0, arc, arc);
			g2.setColor(border);
			g2.setStroke(new BasicStroke(strokeWidth));
			g2.draw(outline);
		} finally {
			g2.dispose();
		}
	}

	/**
	 * Creates a subtle 1px matte border in {@link #BORDER_SUBTLE}.
	 *
	 * @param top top thickness
	 * @param left left thickness
	 * @param bottom bottom thickness
	 * @param right right thickness
	 * @return matte border
	 */
	public static Border createSubtleLineBorder(int top, int left, int bottom, int right) {
		return BorderFactory.createMatteBorder(top, left, bottom, right, BORDER_SUBTLE);
	}

	/**
	 * Creates a crisp popup menu border with 1px control outline and inner padding.
	 *
	 * @return compound popup border
	 */
	public static Border createPopupBorder() {
		return BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(BORDER_CONTROL, 1),
				BorderFactory.createEmptyBorder(5, 5, 5, 5));
	}

	/**
	 * Paints a 3-layer soft drop shadow behind a floating rounded surface.
	 *
	 * @param g2 graphics context
	 * @param x x position
	 * @param y y position
	 * @param width width
	 * @param height height
	 * @param arc corner arc diameter
	 */
	public static void paintFloatingShadow(
			Graphics2D g2, double x, double y, double width, double height, double arc) {
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(new Color(0x27, 0x24, 0x1F, 10));
		g2.fill(new RoundRectangle2D.Double(
				x - 2, y + 1, width + 4, height + 4, arc + 3, arc + 3));
		g2.setColor(new Color(0x27, 0x24, 0x1F, 18));
		g2.fill(new RoundRectangle2D.Double(
				x - 1, y + 1, width + 2, height + 2, arc + 1, arc + 1));
		g2.setColor(new Color(0x27, 0x24, 0x1F, 26));
		g2.fill(new RoundRectangle2D.Double(x, y + 1, width, height + 1, arc, arc));
	}

	/**
	 * Converts a dark-on-light fallback raster icon into a crisp monochrome image
	 * matching the target ink color while stripping outer white pixels.
	 *
	 * @param source source image
	 * @param ink target foreground color
	 * @return tinted ARGB image
	 */
	public static Image tintMonochromeFallback(Image source, Color ink) {
		if (source == null || ink == null) {
			return source;
		}
		Image stripped = makeWhiteBackgroundTransparent(source);
		int width = stripped.getWidth(null);
		int height = stripped.getHeight(null);
		if (width <= 0 || height <= 0) {
			return stripped;
		}
		BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		try {
			g.drawImage(stripped, 0, 0, null);
		} finally {
			g.dispose();
		}
		int[] pixels = out.getRGB(0, 0, width, height, null, 0, width);
		int inkRgb = ink.getRGB() & 0x00FFFFFF;
		for (int i = 0; i < pixels.length; i++) {
			int a = (pixels[i] >>> 24) & 0xFF;
			if (a > 0) {
				int r = (pixels[i] >>> 16) & 0xFF;
				int gCh = (pixels[i] >>> 8) & 0xFF;
				int b = pixels[i] & 0xFF;
				int lum = (r * 30 + gCh * 59 + b * 11) / 100;
				if (lum > 240 && Math.max(r, Math.max(gCh, b)) - Math.min(r, Math.min(gCh, b)) < 20) {
					pixels[i] = 0;
				} else {
					pixels[i] = (a << 24) | inkRgb;
				}
			}
		}
		out.setRGB(0, 0, width, height, pixels, 0, width);
		return out;
	}

	/**
	 * Strips the solid outer white background from legacy RGB toolbar icons so
	 * they blend cleanly into rounded hover/selected tool cards.
	 *
	 * @param source source image
	 * @return ARGB image with transparent outer background
	 */
	public static Image makeWhiteBackgroundTransparent(Image source) {
		if (source == null) {
			return null;
		}
		Image cached = TRANSPARENT_ICON_CACHE.get(source);
		if (cached != null) {
			return cached;
		}

		int width = source.getWidth(null);
		int height = source.getHeight(null);
		if (width <= 0 || height <= 0) {
			return source;
		}

		BufferedImage argb = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = argb.createGraphics();
		g.drawImage(source, 0, 0, null);
		g.dispose();

		int[] pixels = argb.getRGB(0, 0, width, height, null, 0, width);
		boolean[] visited = new boolean[pixels.length];
		ArrayDeque<Integer> queue = new ArrayDeque<>();

		for (int x = 0; x < width; x++) {
			enqueueIfWhiteBackground(x, 0, width, pixels, visited, queue);
			enqueueIfWhiteBackground(x, height - 1, width, pixels, visited, queue);
		}
		for (int y = 1; y < height - 1; y++) {
			enqueueIfWhiteBackground(0, y, width, pixels, visited, queue);
			enqueueIfWhiteBackground(width - 1, y, width, pixels, visited, queue);
		}

		if (queue.isEmpty()) {
			TRANSPARENT_ICON_CACHE.put(source, source);
			return source;
		}

		while (!queue.isEmpty()) {
			int idx = queue.poll();
			pixels[idx] &= 0x00FFFFFF;

			int x = idx % width;
			int y = idx / width;
			if (x > 0) {
				enqueueIfWhiteBackground(x - 1, y, width, pixels, visited, queue);
			}
			if (x + 1 < width) {
				enqueueIfWhiteBackground(x + 1, y, width, pixels, visited, queue);
			}
			if (y > 0) {
				enqueueIfWhiteBackground(x, y - 1, width, pixels, visited, queue);
			}
			if (y + 1 < height) {
				enqueueIfWhiteBackground(x, y + 1, width, pixels, visited, queue);
			}
		}

		// Softly feather 1px antialiased fringe pixels adjacent to cleared background.
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int idx = y * width + x;
				if (visited[idx]) {
					continue;
				}
				if (hasVisitedNeighbor(x, y, width, height, visited)) {
					int argbVal = pixels[idx];
					int a = (argbVal >>> 24) & 0xFF;
					int r = (argbVal >>> 16) & 0xFF;
					int gVal = (argbVal >>> 8) & 0xFF;
					int b = argbVal & 0xFF;
					int minRgb = Math.min(r, Math.min(gVal, b));
					if (a == 255 && minRgb >= 210) {
						double alphaFactor = Math.max(0.0, Math.min(1.0, (255.0 - minRgb) / 45.0));
						int newAlpha = (int) Math.round(alphaFactor * 255.0);
						int newR = unpremultiplyFromWhite(r, alphaFactor);
						int newG = unpremultiplyFromWhite(gVal, alphaFactor);
						int newB = unpremultiplyFromWhite(b, alphaFactor);
						pixels[idx] = (newAlpha << 24) | (newR << 16) | (newG << 8) | newB;
					}
				}
			}
		}

		argb.setRGB(0, 0, width, height, pixels, 0, width);
		TRANSPARENT_ICON_CACHE.put(source, argb);
		return argb;
	}

	private static void enqueueIfWhiteBackground(
			int x, int y, int width, int[] pixels, boolean[] visited, ArrayDeque<Integer> queue) {
		int idx = y * width + x;
		if (visited[idx]) {
			return;
		}
		int argbVal = pixels[idx];
		int a = (argbVal >>> 24) & 0xFF;
		if (a < 255) {
			return;
		}
		int r = (argbVal >>> 16) & 0xFF;
		int g = (argbVal >>> 8) & 0xFF;
		int b = argbVal & 0xFF;
		int min = Math.min(r, Math.min(g, b));
		int max = Math.max(r, Math.max(g, b));
		if (min >= 242 && (max - min) <= 14) {
			visited[idx] = true;
			queue.add(idx);
		}
	}

	private static boolean hasVisitedNeighbor(
			int x, int y, int width, int height, boolean[] visited) {
		int row = y * width;
		if (x > 0 && visited[row + x - 1]) {
			return true;
		}
		if (x + 1 < width && visited[row + x + 1]) {
			return true;
		}
		if (y > 0 && visited[row - width + x]) {
			return true;
		}
		return y + 1 < height && visited[row + width + x];
	}

	private static int unpremultiplyFromWhite(int channel, double alphaFactor) {
		if (alphaFactor <= 0.001) {
			return 0;
		}
		int value = (int) Math.round((channel - 255.0 * (1.0 - alphaFactor)) / alphaFactor);
		return Math.max(0, Math.min(255, value));
	}

	/**
	 * Linearly interpolates two RGBA colors by {@code t} clamped to {@code [0, 1]}.
	 *
	 * @param from starting color
	 * @param to ending color
	 * @param t blend factor
	 * @return interpolated color
	 */
	public static Color lerpColor(Color from, Color to, double t) {
		if (from == null) {
			return to;
		}
		if (to == null) {
			return from;
		}
		double u = Math.max(0.0, Math.min(1.0, t));
		int r = clampChannel(Math.round(from.getRed() + (to.getRed() - from.getRed()) * u));
		int g = clampChannel(Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * u));
		int b = clampChannel(Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * u));
		int a = clampChannel(Math.round(from.getAlpha() + (to.getAlpha() - from.getAlpha()) * u));
		return new Color(r, g, b, a);
	}

	private static int clampChannel(long val) {
		return (int) Math.max(0L, Math.min(255L, val));
	}
}
