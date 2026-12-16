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

import java.awt.event.AdjustmentEvent;
import java.awt.event.AdjustmentListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;

import javax.swing.JScrollBar;
import javax.swing.JScrollPane;

/**
 * Installs exponentially damped vertical wheel/trackpad scrolling on a {@link JScrollPane}
 * driven by the shared {@link OlyGeoFrameClockD}.
 */
public final class OlyGeoSmoothScrollD {

	private static final String INSTALLED_KEY = "OlyGeoSmoothScrollD.installed";
	private static final double WHEEL_RATE = 20.0;
	private static final double TRACKPAD_RATE = 32.0;
	private static final int DEFAULT_UNIT_PX = 42;
	private static final double EPSILON_PX = 0.35;

	private OlyGeoSmoothScrollD() {
	}

	/**
	 * Enables smooth vertical mouse-wheel scrolling on {@code scrollPane}.
	 *
	 * @param scrollPane target Swing scroll pane
	 */
	public static void install(JScrollPane scrollPane) {
		if (scrollPane == null || Boolean.TRUE.equals(scrollPane.getClientProperty(INSTALLED_KEY))) {
			return;
		}
		scrollPane.putClientProperty(INSTALLED_KEY, Boolean.TRUE);
		scrollPane.setWheelScrollingEnabled(false);

		SmoothScrollController controller = new SmoothScrollController(scrollPane);
		scrollPane.addMouseWheelListener(controller);
		scrollPane.addHierarchyListener(controller);
		JScrollBar vbar = scrollPane.getVerticalScrollBar();
		if (vbar != null) {
			vbar.addAdjustmentListener(controller);
		}
	}

	static double clampScrollTarget(double target, int min, int max, int extent) {
		if (!Double.isFinite(target)) {
			return min;
		}
		int upper = Math.max(min, max - Math.max(0, extent));
		return Math.max(min, Math.min(upper, target));
	}

	private static final class SmoothScrollController
			implements MouseWheelListener, AdjustmentListener, HierarchyListener {

		private final JScrollPane scrollPane;
		private final OlyGeoFrameClockD.FrameListener frameListener = this::step;

		private double currentPos;
		private double targetPos;
		private boolean preciseDevice;
		private boolean active;
		private boolean updatingBar;

		private SmoothScrollController(JScrollPane scrollPane) {
			this.scrollPane = scrollPane;
		}

		@Override
		public void mouseWheelMoved(MouseWheelEvent e) {
			if (e.isControlDown() || e.isMetaDown() || e.isAltDown()) {
				return;
			}
			double rawRotation = e.getPreciseWheelRotation();
			if (rawRotation == 0.0 || !Double.isFinite(rawRotation)) {
				return;
			}
			if (e.isShiftDown()) {
				scrollHorizontalDirectly(e, rawRotation);
				return;
			}
			JScrollBar vbar = scrollPane.getVerticalScrollBar();
			if (vbar == null || !vbar.isVisible()) {
				return;
			}
			int maxScroll = vbar.getMaximum() - Math.max(0, vbar.getVisibleAmount());
			if (maxScroll <= vbar.getMinimum()) {
				return;
			}

			e.consume();
			preciseDevice = Math.abs(rawRotation) < 0.85;
			int dir = rawRotation > 0 ? 1 : -1;
			int scrollAmount = e.getScrollType() == MouseWheelEvent.WHEEL_UNIT_SCROLL
					? Math.max(1, e.getScrollAmount())
					: 3;
			double stepPx = Math.max(DEFAULT_UNIT_PX, vbar.getUnitIncrement(dir) * scrollAmount);
			if (!active) {
				currentPos = vbar.getValue();
				targetPos = currentPos;
				active = true;
			}
			targetPos = clampScrollTarget(
					targetPos + rawRotation * stepPx,
					vbar.getMinimum(),
					vbar.getMaximum(),
					vbar.getVisibleAmount());
			OlyGeoFrameClockD.getInstance().register(frameListener);
		}

		private void scrollHorizontalDirectly(MouseWheelEvent e, double rawRotation) {
			JScrollBar hbar = scrollPane.getHorizontalScrollBar();
			if (hbar == null || !hbar.isVisible()) {
				return;
			}
			int dir = rawRotation > 0 ? 1 : -1;
			int scrollAmount = e.getScrollType() == MouseWheelEvent.WHEEL_UNIT_SCROLL
					? Math.max(1, e.getScrollAmount())
					: 3;
			double delta = rawRotation * Math.max(24, hbar.getUnitIncrement(dir) * scrollAmount);
			double next = clampScrollTarget(
					hbar.getValue() + delta,
					hbar.getMinimum(),
					hbar.getMaximum(),
					hbar.getVisibleAmount());
			hbar.setValue((int) Math.round(next));
			e.consume();
		}

		@SuppressWarnings("PMD.UnusedFormalParameter")
		private boolean step(long nowNanos, double dtSec) {
			JScrollBar vbar = scrollPane.getVerticalScrollBar();
			if (vbar == null || !vbar.isVisible() || !scrollPane.isDisplayable()) {
				cancel();
				return false;
			}
			targetPos = clampScrollTarget(
					targetPos, vbar.getMinimum(), vbar.getMaximum(), vbar.getVisibleAmount());
			double rate = preciseDevice ? TRACKPAD_RATE : WHEEL_RATE;
			currentPos = OlyGeoFrameClockD.expApproach(
					currentPos, targetPos, rate, dtSec, EPSILON_PX);

			updatingBar = true;
			try {
				vbar.setValue((int) Math.round(currentPos));
			} finally {
				updatingBar = false;
			}

			if (Math.abs(targetPos - currentPos) <= EPSILON_PX) {
				active = false;
				return false;
			}
			return true;
		}

		private void cancel() {
			active = false;
			OlyGeoFrameClockD.getInstance().unregister(frameListener);
		}

		@Override
		public void adjustmentValueChanged(AdjustmentEvent e) {
			if (!updatingBar && active) {
				cancel();
			}
		}

		@Override
		public void hierarchyChanged(HierarchyEvent e) {
			if ((e.getChangeFlags() & HierarchyEvent.DISPLAYABILITY_CHANGED) != 0
					&& !scrollPane.isDisplayable()) {
				cancel();
			}
		}
	}
}
