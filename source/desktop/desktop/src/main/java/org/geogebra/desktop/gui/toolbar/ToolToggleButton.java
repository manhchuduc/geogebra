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

import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JToggleButton;
import javax.swing.JToolTip;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import org.geogebra.common.main.App;
import org.geogebra.desktop.gui.theme.OlyGeoFrameClockD;
import org.geogebra.desktop.gui.theme.OlyGeoThemeD;

class ToolToggleButton extends JToggleButton
		implements MouseListener, MouseMotionListener, ActionListener {

	private static final long serialVersionUID = 1L;

	private static final int CARD_PADDING = 10;
	private static final int MIN_SQUARE_SIZE = 48;
	private static final double HOVER_FADE_RATE = 22.0;

	private int iconWidth;
	private int iconHeight;
	private boolean showToolTipText = true;
	boolean popupTriangleHighlighting = false;
	boolean popupTriangleClicked = false;
	private boolean popupWasShowingOnPress;
	ModeToggleMenuD menu;

	private final ToolbarD toolbar;
	private final App app;
	int defaultInitialDelay;
	private JToolTip tip;
	private double hoverProgress;
	private double chevronProgress;
	private final OlyGeoFrameClockD.FrameListener frameListener = this::stepHoverTransition;

	ToolToggleButton(ModeToggleMenuD menu, ToolbarD toolbar, App app) {
		super();
		this.menu = menu;
		this.toolbar = toolbar;
		this.app = app;
		setContentAreaFilled(false);
		setBorderPainted(false);
		setFocusPainted(false);
		setOpaque(false);
		setRolloverEnabled(true);
		setBorder(BorderFactory.createEmptyBorder());
		setMargin(new Insets(0, 0, 0, 0));
		setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		// add own listeners
		addMouseListener(this);
		addMouseMotionListener(this);
		addActionListener(this);
	}

	private boolean isHoveredState() {
		return getModel().isRollover()
				|| menu.getMouseOverButton() == this
				|| menu.isPopupShowing();
	}

	private boolean isChevronActiveState() {
		return menu.size > 1 && menu.getMouseOverButton() == this
				&& (popupTriangleHighlighting || menu.isPopupShowing());
	}

	@SuppressWarnings("PMD.UnusedFormalParameter")
	private boolean stepHoverTransition(long nowNanos, double dtSec) {
		double targetHover = isHoveredState() && isEnabled() ? 1.0 : 0.0;
		double targetChevron = isChevronActiveState() && isEnabled() ? 1.0 : 0.0;
		hoverProgress = OlyGeoFrameClockD.expApproach(
				hoverProgress, targetHover, HOVER_FADE_RATE, dtSec, 0.005);
		chevronProgress = OlyGeoFrameClockD.expApproach(
				chevronProgress, targetChevron, HOVER_FADE_RATE, dtSec, 0.005);
		repaint();
		return Math.abs(targetHover - hoverProgress) > 0.005
				|| Math.abs(targetChevron - chevronProgress) > 0.005;
	}

	private void syncHoverTransition() {
		double targetHover = isHoveredState() && isEnabled() ? 1.0 : 0.0;
		double targetChevron = isChevronActiveState() && isEnabled() ? 1.0 : 0.0;
		if (Math.abs(targetHover - hoverProgress) > 0.005
				|| Math.abs(targetChevron - chevronProgress) > 0.005) {
			OlyGeoFrameClockD.getInstance().register(frameListener);
		} else {
			OlyGeoFrameClockD.getInstance().unregister(frameListener);
		}
	}

	@Override
	public void setSelected(boolean b) {
		super.setSelected(b);
		syncHoverTransition();
		repaint();
	}

	@Override
	public void removeNotify() {
		OlyGeoFrameClockD.getInstance().unregister(frameListener);
		super.removeNotify();
	}

	@Override
	public String getToolTipText() {
		if (showToolTipText) {
			return super.getToolTipText();
		}
		return null;
	}

	// set mode
	@Override
	public void actionPerformed(ActionEvent e) {
		app.setMode(Integer.parseInt(e.getActionCommand()));
	}

	@Override
	public void setIcon(Icon icon) {
		super.setIcon(icon);
		if (icon == null) {
			return;
		}
		iconWidth = icon.getIconWidth();
		iconHeight = icon.getIconHeight();
		int side = Math.max(MIN_SQUARE_SIZE, Math.max(iconWidth, iconHeight) + 2 * CARD_PADDING);
		Dimension dim = new Dimension(side, side);
		setPreferredSize(dim);
		setMinimumSize(dim);
		setMaximumSize(dim);
	}

	@Override
	public void paint(Graphics g) {
		syncHoverTransition();
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(
					RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(
					RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

			int w = getWidth();
			int h = getHeight();

			RoundRectangle2D.Double card = new RoundRectangle2D.Double(2, 2, w - 4.0, h - 4.0, 10, 10);
			RoundRectangle2D.Double outline =
					new RoundRectangle2D.Double(2.5, 2.5, w - 5.0, h - 5.0, 10, 10);

			if (isSelected()) {
				g2.setColor(OlyGeoThemeD.SURFACE_ACTIVE);
				g2.fill(card);
				g2.setColor(OlyGeoThemeD.ACCENT);
				g2.setStroke(new BasicStroke(1.35f));
				g2.draw(outline);
			} else {
				g2.setColor(OlyGeoThemeD.lerpColor(
						OlyGeoThemeD.SURFACE_WHITE, OlyGeoThemeD.SURFACE_HOVER, hoverProgress));
				g2.fill(card);
				g2.setColor(OlyGeoThemeD.lerpColor(
						OlyGeoThemeD.BORDER_TOOL_IDLE, OlyGeoThemeD.BORDER_CONTROL, hoverProgress));
				g2.setStroke(new BasicStroke(1f));
				g2.draw(outline);
			}

			super.paint(g2);

			// Minimalist bottom-right down-chevron when tool has submenu choices
			if (menu.size > 1) {
				double cx = w - 9.0;
				double cy = h - 8.5;
				if (chevronProgress > 0.01) {
					int pillAlpha = (int) Math.round(
							OlyGeoThemeD.SURFACE_PRESSED.getAlpha() * chevronProgress);
					g2.setColor(new java.awt.Color(
							OlyGeoThemeD.SURFACE_PRESSED.getRed(),
							OlyGeoThemeD.SURFACE_PRESSED.getGreen(),
							OlyGeoThemeD.SURFACE_PRESSED.getBlue(),
							Math.max(0, Math.min(255, pillAlpha))));
					g2.fill(new Ellipse2D.Double(cx - 5.5, cy - 5.0, 11.0, 10.0));
				}

				Path2D.Double chevron = new Path2D.Double();
				chevron.moveTo(cx - 2.8, cy - 1.4);
				chevron.lineTo(cx, cy + 1.5);
				chevron.lineTo(cx + 2.8, cy - 1.4);

				if (isSelected()) {
					g2.setColor(OlyGeoThemeD.ACCENT);
				} else {
					g2.setColor(OlyGeoThemeD.lerpColor(
							OlyGeoThemeD.INK_MUTED, OlyGeoThemeD.ACCENT, chevronProgress));
				}
				g2.setStroke(new BasicStroke(1.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g2.draw(chevron);
			}
		} finally {
			g2.dispose();
		}
	}

	static int getPopupZoneTopY(int buttonHeight) {
		if (buttonHeight <= 0) {
			return 0;
		}
		int cardHeight = Math.max(1, buttonHeight - 4);
		return 2 + cardHeight * 2 / 3;
	}

	static boolean isInPopupZone(int y, int buttonHeight) {
		return buttonHeight > 0 && y >= getPopupZoneTopY(buttonHeight) && y < buttonHeight;
	}

	private boolean popupTriangleClicked(int y) {
		popupTriangleClicked = menu.size > 1 && isInPopupZone(y, getHeight());
		return popupTriangleClicked;
	}

	@Override
	public void mouseClicked(MouseEvent e) {
		if (!menu.isPopupShowing() && menu.size > 1 && e.getClickCount() == 2) {
			showToolTipText = false;
			menu.setPopupVisible(true);
		} else if (menu.isPopupShowing() && !popupTriangleClicked(e.getY())
				&& e.getClickCount() == 1) {
			menu.setPopupVisible(false);
		}
	}

	@Override
	public void mouseEntered(MouseEvent arg0) {
		defaultInitialDelay = ToolTipManager.sharedInstance().getInitialDelay();
		menu.cancelPopupHide();
		if (toolbar.preventToolTipDelay()) {
			ToolTipManager.sharedInstance().setInitialDelay(0);
		}
		showToolTipText = !menu.isPopupShowing();
		menu.setMouseOverButton(this);
		boolean inZone = menu.size > 1 && isInPopupZone(arg0.getY(), getHeight());
		if (popupTriangleHighlighting != inZone) {
			popupTriangleHighlighting = inZone;
		}
		syncHoverTransition();
		repaint();
	}

	@Override
	public void mousePressed(MouseEvent e) {
		popupWasShowingOnPress = menu.isPopupShowing();
		popupTriangleClicked(e.getY());
		if (popupWasShowingOnPress) {
			menu.setPopupVisible(false);
		}
		syncHoverTransition();
	}

	@Override
	public void mouseExited(MouseEvent arg0) {
		ToolTipManager toolTipManager = ToolTipManager.sharedInstance();
		// Force-hide the tooltip even when the pointer exits into the tooltip.
		toolTipManager.mousePressed(arg0);
		menu.setMouseOverButton(null);
		if (popupTriangleHighlighting) {
			popupTriangleHighlighting = false;
		}

		menu.schedulePopupHide();

		toolTipManager.setInitialDelay(defaultInitialDelay);
		showToolTipText = true;
		syncHoverTransition();
		repaint();
	}

	@Override
	public void mouseReleased(MouseEvent e) {
		boolean shouldOpenPopup = SwingUtilities.isLeftMouseButton(e)
				&& !popupWasShowingOnPress
				&& popupTriangleClicked
				&& menu.size > 1
				&& contains(e.getPoint())
				&& isInPopupZone(e.getY(), getHeight())
				&& !menu.isPopupShowing();
		popupWasShowingOnPress = false;
		if (shouldOpenPopup) {
			showToolTipText = false;
			menu.setPopupVisible(true);
		}
		syncHoverTransition();
	}

	@Override
	public void doClick() {
		super.doClick();
		if (!hasFocus()) {
			requestFocusInWindow();
		}
	}

	@Override
	public void mouseDragged(MouseEvent e) {
		// Dragging over the popup arrow should not open the menu.
	}

	@Override
	public void mouseMoved(MouseEvent e) {
		showToolTipText = !menu.isPopupShowing();

		// highlight popup menu chevron
		if (menu.size > 1 && popupTriangleHighlighting != popupTriangleClicked(e.getY())) {
			popupTriangleHighlighting = !popupTriangleHighlighting;
			repaint();
		}
		syncHoverTransition();
	}

	@Override
	public JToolTip createToolTip() {
		tip = super.createToolTip();
		tip.setBorder(BorderFactory.createCompoundBorder(
				tip.getBorder(), BorderFactory.createEmptyBorder(5, 5, 5, 5)));

		return tip;
	}

	@Override
	public Point getToolTipLocation(MouseEvent event) {
		Point p = new Point();
		switch (app.getToolbarPosition()) {
			case SwingConstants.NORTH:
				p.y = this.getY() + this.getHeight();
				p.x = this.getX();
				break;
			default:
			case SwingConstants.SOUTH:
				p.y = this.getY();
				p.x = this.getX();
				if (tip != null) {
					p.y -= tip.getHeight();
				} else {
					p.y += this.getHeight();
				}
				break;
			case SwingConstants.WEST:
				p.y = this.getY();
				p.x = this.getX() + this.getWidth();
				break;
			case SwingConstants.EAST:
				p.y = this.getY();
				p.x = this.getX();
				if (tip != null) {
					p.x -= tip.getWidth();
				} else {
					p.x += this.getWidth();
				}
				break;
		}
		return p;
	}
}
