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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.desktop.gui.theme.OlyGeoFrameClockD;
import org.geogebra.desktop.gui.theme.OlyGeoThemeD;
import org.geogebra.desktop.main.AppD;

/**
 * Lightweight layered HUD host around a 2D {@link EuclidianViewJPanelD} canvas,
 * providing olyGeo-style floating bottom-left circular Quick Move FAB and
 * bottom-right Zoom/Home capsule without altering canvas rendering or exports.
 */
public class OlyGeoCanvasHudD extends JLayeredPane {

	private static final long serialVersionUID = 1L;

	private static final int QUICK_MOVE_MARGIN_LEFT = 16;
	private static final int QUICK_MOVE_MARGIN_BOTTOM = 18;
	private static final int QUICK_MOVE_SIZE = 44;

	private static final int PILL_MARGIN_RIGHT = 18;
	private static final int PILL_MARGIN_BOTTOM = 18;
	private static final int PILL_WIDTH = 42;
	private static final int PILL_HEIGHT = 124;
	private static final double TRANSITION_RATE = 22.0;

	private static final Color HUD_BORDER = new Color(0xC2, 0xB8, 0xA6);
	private static final Color FAB_PRESSED = new Color(0x14, 0x12, 0x10);
	private static final double ZOOM_STEP = 1.25;

	private final AppD app;
	private final EuclidianView view;
	private final JPanel evJPanel;
	private final QuickMoveButton quickMoveButton;
	private final ViewControlsPill viewControlsPill;

	/**
	 * @param app desktop application
	 * @param view euclidian view controlled by HUD
	 * @param evJPanel canvas panel
	 */
	public OlyGeoCanvasHudD(AppD app, EuclidianView view, JPanel evJPanel) {
		this.app = app;
		this.view = view;
		this.evJPanel = evJPanel;

		setOpaque(false);
		setLayout(null);

		quickMoveButton = new QuickMoveButton();
		viewControlsPill = new ViewControlsPill();

		add(evJPanel, JLayeredPane.DEFAULT_LAYER);
		add(quickMoveButton, JLayeredPane.PALETTE_LAYER);
		add(viewControlsPill, JLayeredPane.PALETTE_LAYER);
	}

	@Override
	public boolean isOptimizedDrawingEnabled() {
		// Required so PALETTE_LAYER overlays repaint cleanly above DEFAULT_LAYER.
		return false;
	}

	@Override
	public Dimension getPreferredSize() {
		return evJPanel.getPreferredSize();
	}

	@Override
	public Dimension getMinimumSize() {
		return evJPanel.getMinimumSize();
	}

	@Override
	public void doLayout() {
		int w = getWidth();
		int h = getHeight();
		evJPanel.setBounds(0, 0, w, h);

		boolean showHud = w >= 80 && h >= 80;
		quickMoveButton.setVisible(showHud);
		viewControlsPill.setVisible(w >= 90 && h >= 150);

		quickMoveButton.setBounds(
				QUICK_MOVE_MARGIN_LEFT,
				Math.max(8, h - QUICK_MOVE_SIZE - QUICK_MOVE_MARGIN_BOTTOM),
				QUICK_MOVE_SIZE,
				QUICK_MOVE_SIZE);
		viewControlsPill.setBounds(
				Math.max(8, w - PILL_WIDTH - PILL_MARGIN_RIGHT),
				Math.max(8, h - PILL_HEIGHT - PILL_MARGIN_BOTTOM),
				PILL_WIDTH,
				PILL_HEIGHT);
	}

	/**
	 * Updates floating controls when active GeoGebra tool mode changes.
	 */
	public void syncModeState() {
		quickMoveButton.onModeUpdated();
	}

	/**
	 * Updates localized tooltips on HUD buttons.
	 */
	public void updateLabels() {
		quickMoveButton.updateTooltip();
		viewControlsPill.updateLabels();
	}

	JButton getQuickMoveButton() {
		return quickMoveButton;
	}

	JButton getZoomInButton() {
		return viewControlsPill.zoomInButton;
	}

	JButton getZoomOutButton() {
		return viewControlsPill.zoomOutButton;
	}

	JButton getResetViewButton() {
		return viewControlsPill.resetViewButton;
	}

	private final class QuickMoveButton extends JButton {

		private static final long serialVersionUID = 1L;
		private boolean hovered = false;
		private double hoverProgress;
		private double activeProgress;
		private final OlyGeoFrameClockD.FrameListener frameListener = this::stepTransition;

		private QuickMoveButton() {
			setOpaque(false);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setFocusable(false);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			activeProgress = app.getMode() == EuclidianConstants.MODE_MOVE ? 1.0 : 0.0;
			updateTooltip();

			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseEntered(MouseEvent e) {
					hovered = true;
					syncTransition();
					repaint();
				}

				@Override
				public void mouseExited(MouseEvent e) {
					hovered = false;
					syncTransition();
					repaint();
				}
			});
			addActionListener(e -> {
				app.setMoveMode();
				evJPanel.requestFocusInWindow();
				onModeUpdated();
			});
		}

		private void onModeUpdated() {
			syncTransition();
			repaint();
		}

		@SuppressWarnings("PMD.UnusedFormalParameter")
		private boolean stepTransition(long nowNanos, double dtSec) {
			double targetHover = hovered ? 1.0 : 0.0;
			double targetActive = app.getMode() == EuclidianConstants.MODE_MOVE ? 1.0 : 0.0;
			hoverProgress = OlyGeoFrameClockD.expApproach(
					hoverProgress, targetHover, TRANSITION_RATE, dtSec, 0.005);
			activeProgress = OlyGeoFrameClockD.expApproach(
					activeProgress, targetActive, TRANSITION_RATE, dtSec, 0.005);
			repaint();
			return Math.abs(targetHover - hoverProgress) > 0.005
					|| Math.abs(targetActive - activeProgress) > 0.005;
		}

		private void syncTransition() {
			double targetHover = hovered ? 1.0 : 0.0;
			double targetActive = app.getMode() == EuclidianConstants.MODE_MOVE ? 1.0 : 0.0;
			if (Math.abs(targetHover - hoverProgress) > 0.005
					|| Math.abs(targetActive - activeProgress) > 0.005) {
				OlyGeoFrameClockD.getInstance().register(frameListener);
			} else {
				OlyGeoFrameClockD.getInstance().unregister(frameListener);
			}
		}

		@Override
		public void removeNotify() {
			OlyGeoFrameClockD.getInstance().unregister(frameListener);
			super.removeNotify();
		}

		private void updateTooltip() {
			setToolTipText(app.getLocalization().getMenu("Move") + " (Esc)");
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			try {
				g2.setRenderingHint(
						RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setRenderingHint(
						RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

				int w = getWidth();
				int h = getHeight();
				double x = 3;
				double y = 3;
				double bw = w - 6;
				double bh = h - 6;
				double arc = bw;

				OlyGeoThemeD.paintFloatingShadow(g2, x, y, bw, bh, arc);

				boolean pressed = getModel().isPressed();
				Color inactiveFill = pressed
						? OlyGeoThemeD.SURFACE_PRESSED
						: OlyGeoThemeD.lerpColor(
								OlyGeoThemeD.SURFACE_WHITE, OlyGeoThemeD.SURFACE_HOVER, hoverProgress);
				Color inactiveBorder = OlyGeoThemeD.lerpColor(
						HUD_BORDER, OlyGeoThemeD.INK_MUTED, pressed ? 1.0 : hoverProgress);
				Color activeFill = pressed ? FAB_PRESSED : OlyGeoThemeD.FAB_DARK;
				Color activeBorder = OlyGeoThemeD.FAB_DARK;

				Color fill = OlyGeoThemeD.lerpColor(inactiveFill, activeFill, activeProgress);
				Color border = OlyGeoThemeD.lerpColor(inactiveBorder, activeBorder, activeProgress);
				float strokeWidth = (float) (1.3 - 0.3 * activeProgress);

				RoundRectangle2D.Double shape = new RoundRectangle2D.Double(x, y, bw, bh, arc, arc);
				g2.setColor(fill);
				g2.fill(shape);
				g2.setColor(border);
				g2.setStroke(new BasicStroke(strokeWidth));
				g2.draw(shape);

				// olyGeo cursor arrow icon path in 24x24 viewBox: M6 3 L18 12 L11 13 L8 20 Z
				double scale = 19.0 / 24.0;
				double ox = (w - 24.0 * scale) / 2.0;
				double oy = (h - 24.0 * scale) / 2.0;
				Path2D.Double cursor = new Path2D.Double();
				cursor.moveTo(ox + 6 * scale, oy + 3 * scale);
				cursor.lineTo(ox + 18 * scale, oy + 12 * scale);
				cursor.lineTo(ox + 11 * scale, oy + 13 * scale);
				cursor.lineTo(ox + 8 * scale, oy + 20 * scale);
				cursor.closePath();

				g2.setColor(OlyGeoThemeD.SURFACE_WHITE);
				g2.fill(cursor);
				Color arrowOutline = OlyGeoThemeD.lerpColor(
						OlyGeoThemeD.INK_PRIMARY, OlyGeoThemeD.SURFACE_WHITE, activeProgress);
				float arrowStroke = (float) (1.75 - 0.25 * activeProgress);
				g2.setColor(arrowOutline);
				g2.setStroke(new BasicStroke(arrowStroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g2.draw(cursor);
			} finally {
				g2.dispose();
			}
		}
	}

	private final class ViewControlsPill extends JPanel {

		private static final long serialVersionUID = 1L;
		private final PillIconButton zoomInButton;
		private final PillIconButton zoomOutButton;
		private final PillIconButton resetViewButton;

		private ViewControlsPill() {
			setOpaque(false);
			setLayout(new GridLayout(3, 1, 0, 0));
			setBorder(BorderFactory.createEmptyBorder(5, 4, 5, 4));

			zoomInButton = new PillIconButton(PillKind.ZOOM_IN);
			zoomOutButton = new PillIconButton(PillKind.ZOOM_OUT);
			resetViewButton = new PillIconButton(PillKind.HOME);

			zoomInButton.addActionListener(e -> {
				if (view instanceof EuclidianViewD viewD) {
					viewD.getSmoothCamera().animateZoomAroundCenter(ZOOM_STEP);
				} else {
					view.zoomAroundCenter(ZOOM_STEP);
				}
				evJPanel.requestFocusInWindow();
			});
			zoomOutButton.addActionListener(e -> {
				if (view instanceof EuclidianViewD viewD) {
					viewD.getSmoothCamera().animateZoomAroundCenter(1.0 / ZOOM_STEP);
				} else {
					view.zoomAroundCenter(1.0 / ZOOM_STEP);
				}
				evJPanel.requestFocusInWindow();
			});
			resetViewButton.addActionListener(e -> {
				view.setStandardView(true);
				evJPanel.requestFocusInWindow();
			});

			add(zoomInButton);
			add(zoomOutButton);
			add(resetViewButton);
			updateLabels();
		}

		private void updateLabels() {
			zoomInButton.setToolTipText(app.getLocalization().getMenu("ZoomIn"));
			zoomOutButton.setToolTipText(app.getLocalization().getMenu("ZoomOut"));
			resetViewButton.setToolTipText(app.getLocalization().getMenu("StandardView"));
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			try {
				g2.setRenderingHint(
						RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				int w = getWidth();
				int h = getHeight();
				double x = 3;
				double y = 3;
				double pw = w - 6;
				double ph = h - 6;
				double arc = pw;

				OlyGeoThemeD.paintFloatingShadow(g2, x, y, pw, ph, arc);

				RoundRectangle2D.Double pill = new RoundRectangle2D.Double(x, y, pw, ph, arc, arc);
				g2.setColor(OlyGeoThemeD.SURFACE_WHITE);
				g2.fill(pill);
				g2.setColor(HUD_BORDER);
				g2.setStroke(new BasicStroke(1.2f));
				g2.draw(pill);
			} finally {
				g2.dispose();
			}
		}
	}

	private enum PillKind {
		ZOOM_IN,
		ZOOM_OUT,
		HOME
	}

	private static final class PillIconButton extends JButton {

		private static final long serialVersionUID = 1L;
		private final PillKind kind;
		private boolean hovered = false;
		private double hoverProgress;
		private final OlyGeoFrameClockD.FrameListener frameListener = this::stepTransition;

		private PillIconButton(PillKind kind) {
			this.kind = kind;
			setOpaque(false);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setFocusable(false);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseEntered(MouseEvent e) {
					hovered = true;
					syncTransition();
					repaint();
				}

				@Override
				public void mouseExited(MouseEvent e) {
					hovered = false;
					syncTransition();
					repaint();
				}
			});
		}

		@SuppressWarnings("PMD.UnusedFormalParameter")
		private boolean stepTransition(long nowNanos, double dtSec) {
			double target = hovered ? 1.0 : 0.0;
			hoverProgress = OlyGeoFrameClockD.expApproach(
					hoverProgress, target, TRANSITION_RATE, dtSec, 0.005);
			repaint();
			return Math.abs(target - hoverProgress) > 0.005;
		}

		private void syncTransition() {
			double target = hovered ? 1.0 : 0.0;
			if (Math.abs(target - hoverProgress) > 0.005) {
				OlyGeoFrameClockD.getInstance().register(frameListener);
			} else {
				OlyGeoFrameClockD.getInstance().unregister(frameListener);
			}
		}

		@Override
		public void removeNotify() {
			OlyGeoFrameClockD.getInstance().unregister(frameListener);
			super.removeNotify();
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			try {
				g2.setRenderingHint(
						RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setRenderingHint(
						RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

				int w = getWidth();
				int h = getHeight();

				if (kind == PillKind.HOME) {
					g2.setColor(OlyGeoThemeD.BORDER_SUBTLE);
					g2.setStroke(new BasicStroke(1f));
					g2.draw(new Line2D.Double(4, 1, w - 4, 1));
				}

				boolean pressed = getModel().isPressed();
				if (pressed || hoverProgress > 0.01) {
					Color hoverTransparent = new Color(
							OlyGeoThemeD.SURFACE_HOVER.getRed(),
							OlyGeoThemeD.SURFACE_HOVER.getGreen(),
							OlyGeoThemeD.SURFACE_HOVER.getBlue(),
							0);
					Color bg = pressed
							? OlyGeoThemeD.SURFACE_PRESSED
							: OlyGeoThemeD.lerpColor(
									hoverTransparent, OlyGeoThemeD.SURFACE_HOVER, hoverProgress);
					g2.setColor(bg);
					double insetX = 2;
					double insetY = kind == PillKind.HOME ? 3 : 2;
					double bw = w - 4;
					double bh = h - insetY - 2;
					double arc = kind == PillKind.HOME ? Math.min(bw, bh) : bw;
					g2.fill(new RoundRectangle2D.Double(insetX, insetY, bw, bh, arc, arc));
				}

				g2.setColor(OlyGeoThemeD.lerpColor(
						OlyGeoThemeD.INK_PRIMARY, OlyGeoThemeD.ACCENT, hoverProgress));
				g2.setStroke(new BasicStroke(1.75f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

				double cx = w / 2.0;
				double cy = (h / 2.0) + (kind == PillKind.HOME ? 1.0 : 0.0);

				switch (kind) {
					case ZOOM_IN:
						g2.draw(new Line2D.Double(cx - 5, cy, cx + 5, cy));
						g2.draw(new Line2D.Double(cx, cy - 5, cx, cy + 5));
						break;
					case ZOOM_OUT:
						g2.draw(new Line2D.Double(cx - 5, cy, cx + 5, cy));
						break;
					case HOME:
						double s = 17.0 / 24.0;
						double ox = cx - 12.0 * s;
						double oy = cy - 11.5 * s;
						Path2D.Double roof = new Path2D.Double();
						roof.moveTo(ox + 3 * s, oy + 11 * s);
						roof.lineTo(ox + 12 * s, oy + 3 * s);
						roof.lineTo(ox + 21 * s, oy + 11 * s);
						g2.draw(roof);

						Path2D.Double walls = new Path2D.Double();
						walls.moveTo(ox + 6 * s, oy + 9 * s);
						walls.lineTo(ox + 6 * s, oy + 20 * s);
						walls.lineTo(ox + 18 * s, oy + 20 * s);
						walls.lineTo(ox + 18 * s, oy + 9 * s);
						g2.draw(walls);

						Path2D.Double door = new Path2D.Double();
						door.moveTo(ox + 9 * s, oy + 20 * s);
						door.lineTo(ox + 9 * s, oy + 13 * s);
						door.lineTo(ox + 15 * s, oy + 13 * s);
						door.lineTo(ox + 15 * s, oy + 20 * s);
						g2.draw(door);
						break;
				}
			} finally {
				g2.dispose();
			}
		}
	}
}
