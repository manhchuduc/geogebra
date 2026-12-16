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

import org.geogebra.common.euclidian.EuclidianController;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.main.settings.EuclidianSettings;
import org.geogebra.common.util.DoubleUtil;
import org.geogebra.desktop.gui.theme.OlyGeoFrameClockD;

/**
 * High-frequency frame-clock-driven camera animator delivering smooth ease-out zooms,
 * reset-view transitions, bounds fitting, and adaptive wheel/trackpad zooming on desktop 2D views.
 */
final class OlyGeoSmoothCameraD {

	static final double MIN_SCALE = 1e-3;
	static final double MAX_SCALE = 1e6;
	static final double WHEEL_SMOOTH_RATE = 17.5;
	static final double TRACKPAD_SMOOTH_RATE = 28.0;

	private static final double EASE_ZOOM_DURATION_SEC = 0.22;
	private static final double EASE_HOME_DURATION_SEC = 0.24;
	private static final double EASE_PAN_DURATION_SEC = 0.22;
	private static final double EASE_BOUNDS_DURATION_SEC = 0.24;

	private final EuclidianViewD view;
	private final OlyGeoFrameClockD.FrameListener frameListener = this::step;

	private MotionMode mode = MotionMode.IDLE;
	private long startNanos;
	private double durationSec;
	private boolean pendingStoreUndo;
	private boolean activePreciseWheel;

	private double anchorScreenX;
	private double anchorScreenY;
	private double anchorWorldX;
	private double anchorWorldY;

	private double startXZero;
	private double startYZero;
	private double startXScale;
	private double startYScale;

	private double targetXZero;
	private double targetYZero;
	private double targetXScale;
	private double targetYScale;
	private double scaleRatio = 1.0;

	OlyGeoSmoothCameraD(EuclidianViewD view) {
		this.view = view;
	}

	static double easeOutCubic(double t) {
		double clamped = Math.max(0.0, Math.min(1.0, t));
		double inv = 1.0 - clamped;
		return 1.0 - inv * inv * inv;
	}

	static double clampScale(double scale) {
		if (!Double.isFinite(scale) || scale <= 0) {
			return EuclidianView.SCALE_STANDARD;
		}
		return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
	}

	static double interpolateLogScale(double startScale, double targetScale, double progress) {
		double clamped = Math.max(0.0, Math.min(1.0, progress));
		double s = clampScale(startScale);
		double t = clampScale(targetScale);
		return Math.exp(Math.log(s) + (Math.log(t) - Math.log(s)) * clamped);
	}

	static double selectWheelSmoothRate(boolean preciseDevice) {
		return preciseDevice ? TRACKPAD_SMOOTH_RATE : WHEEL_SMOOTH_RATE;
	}

	static double[] computeTargetCoordSystemForBounds(
			double xmin, double xmax, double ymin, double ymax,
			int visibleWidth, int visibleHeight, int visibleFromX) {
		if (!Double.isFinite(xmin) || !Double.isFinite(xmax)
				|| !Double.isFinite(ymin) || !Double.isFinite(ymax)
				|| xmax <= xmin || ymax <= ymin
				|| visibleWidth <= 0 || visibleHeight <= 0) {
			return null;
		}
		double calcXscale = clampScale(visibleWidth / (xmax - xmin));
		double calcYscale = clampScale(visibleHeight / (ymax - ymin));
		double calcXzero = calcXscale * -xmin + visibleFromX;
		double calcYzero = calcYscale * ymax;
		return new double[] { calcXzero, calcYzero, calcXscale, calcYscale };
	}

	boolean isAnimating() {
		return mode != MotionMode.IDLE;
	}

	void stop() {
		OlyGeoFrameClockD.getInstance().unregister(frameListener);
		mode = MotionMode.IDLE;
		pendingStoreUndo = false;
		activePreciseWheel = false;
	}

	void addWheelZoom(double screenX, double screenY, double factor) {
		addWheelZoom(screenX, screenY, factor, false);
	}

	void addWheelZoom(double screenX, double screenY, double factor, boolean preciseDevice) {
		if (!view.isZoomable() || !Double.isFinite(factor) || factor <= 0) {
			return;
		}
		view.getCanvasFeedback().clearHoverImmediate();
		if (mode == MotionMode.WHEEL_ZOOM) {
			if (Math.hypot(screenX - anchorScreenX, screenY - anchorScreenY) > 1.0) {
				anchorScreenX = screenX;
				anchorScreenY = screenY;
				anchorWorldX = view.toRealWorldCoordX(screenX);
				anchorWorldY = view.toRealWorldCoordY(screenY);
			}
			activePreciseWheel = preciseDevice;
			targetXScale = clampScale(targetXScale * factor);
			targetYScale = clampScale(targetXScale * scaleRatio);
		} else {
			stop();
			mode = MotionMode.WHEEL_ZOOM;
			activePreciseWheel = preciseDevice;
			anchorScreenX = screenX;
			anchorScreenY = screenY;
			anchorWorldX = view.toRealWorldCoordX(screenX);
			anchorWorldY = view.toRealWorldCoordY(screenY);
			double curX = clampScale(view.getXscale());
			double curY = clampScale(view.getYscale());
			scaleRatio = curY / curX;
			targetXScale = clampScale(curX * factor);
			targetYScale = clampScale(targetXScale * scaleRatio);
		}

		if (!canAnimate()) {
			finishImmediately(
					anchorScreenX - anchorWorldX * targetXScale,
					anchorScreenY + anchorWorldY * targetYScale,
					targetXScale,
					targetYScale,
					false);
			return;
		}
		OlyGeoFrameClockD.getInstance().register(frameListener);
	}

	void animateZoomAroundCenter(double factor) {
		double cx = view.getWidth() / 2.0;
		double cy = view.getHeight() / 2.0;
		animateZoomAt(cx, cy, factor, false);
	}

	void animateZoomAt(double screenX, double screenY, double factor, boolean storeUndo) {
		if (!view.isZoomable() || !Double.isFinite(factor) || factor <= 0) {
			return;
		}
		view.getCanvasFeedback().clearHoverImmediate();
		long now = System.nanoTime();
		if (mode == MotionMode.EASE_ANCHORED_ZOOM
				&& Math.hypot(screenX - anchorScreenX, screenY - anchorScreenY) <= 4.0) {
			startXScale = clampScale(view.getXscale());
			startYScale = clampScale(view.getYscale());
			targetXScale = clampScale(targetXScale * factor);
			targetYScale = clampScale(targetXScale * scaleRatio);
			anchorScreenX = screenX;
			anchorScreenY = screenY;
			anchorWorldX = view.toRealWorldCoordX(screenX);
			anchorWorldY = view.toRealWorldCoordY(screenY);
			startNanos = now;
			durationSec = EASE_ZOOM_DURATION_SEC;
			pendingStoreUndo = pendingStoreUndo || storeUndo;
		} else {
			stop();
			mode = MotionMode.EASE_ANCHORED_ZOOM;
			anchorScreenX = screenX;
			anchorScreenY = screenY;
			anchorWorldX = view.toRealWorldCoordX(screenX);
			anchorWorldY = view.toRealWorldCoordY(screenY);
			startXScale = clampScale(view.getXscale());
			startYScale = clampScale(view.getYscale());
			scaleRatio = startYScale / startXScale;
			targetXScale = clampScale(startXScale * factor);
			targetYScale = clampScale(targetXScale * scaleRatio);
			startNanos = now;
			durationSec = EASE_ZOOM_DURATION_SEC;
			pendingStoreUndo = storeUndo;
		}

		double finalXZero = anchorScreenX - anchorWorldX * targetXScale;
		double finalYZero = anchorScreenY + anchorWorldY * targetYScale;
		if (!canAnimate()) {
			finishImmediately(finalXZero, finalYZero, targetXScale, targetYScale, pendingStoreUndo);
			return;
		}
		OlyGeoFrameClockD.getInstance().register(frameListener);
	}

	void animateToStandardView(boolean storeUndo) {
		if (!view.isZoomable()) {
			return;
		}
		view.getCanvasFeedback().clearHoverImmediate();
		double stdXZero = view.getXZeroStandard();
		double stdYZero = view.getYZeroStandard();
		double stdScale = EuclidianView.SCALE_STANDARD;

		if (DoubleUtil.isEqual(view.getXZero(), stdXZero)
				&& DoubleUtil.isEqual(view.getYZero(), stdYZero)
				&& DoubleUtil.isEqual(view.getXscale(), stdScale)
				&& DoubleUtil.isEqual(view.getYscale(), stdScale)) {
			stop();
			return;
		}

		stop();
		mode = MotionMode.EASE_HOME;
		startXZero = view.getXZero();
		startYZero = view.getYZero();
		startXScale = clampScale(view.getXscale());
		startYScale = clampScale(view.getYscale());
		targetXZero = stdXZero;
		targetYZero = stdYZero;
		targetXScale = stdScale;
		targetYScale = stdScale;
		startNanos = System.nanoTime();
		durationSec = EASE_HOME_DURATION_SEC;
		pendingStoreUndo = storeUndo;

		if (!canAnimate()) {
			finishImmediately(targetXZero, targetYZero, targetXScale, targetYScale, pendingStoreUndo);
			return;
		}
		OlyGeoFrameClockD.getInstance().register(frameListener);
	}

	void animateToBounds(
			double xmin, double xmax, double ymin, double ymax, boolean storeUndo) {
		if (!view.isZoomable()) {
			return;
		}
		int visW = view.getVisibleWidth() > 0 ? view.getVisibleWidth() : view.getWidth();
		int visH = view.getVisibleHeight() > 0 ? view.getVisibleHeight() : view.getHeight();
		EuclidianSettings settings = view.getSettings();
		int visibleFromX = settings != null ? settings.getVisibleFromX() : 0;
		double[] dest = computeTargetCoordSystemForBounds(
				xmin, xmax, ymin, ymax, visW, visH, visibleFromX);
		if (dest == null) {
			return;
		}
		view.getCanvasFeedback().clearHoverImmediate();

		if (DoubleUtil.isEqual(view.getXZero(), dest[0])
				&& DoubleUtil.isEqual(view.getYZero(), dest[1])
				&& DoubleUtil.isEqual(view.getXscale(), dest[2])
				&& DoubleUtil.isEqual(view.getYscale(), dest[3])) {
			stop();
			return;
		}

		stop();
		mode = MotionMode.EASE_BOUNDS;
		startXZero = view.getXZero();
		startYZero = view.getYZero();
		startXScale = clampScale(view.getXscale());
		startYScale = clampScale(view.getYscale());
		targetXZero = dest[0];
		targetYZero = dest[1];
		targetXScale = dest[2];
		targetYScale = dest[3];
		startNanos = System.nanoTime();
		durationSec = EASE_BOUNDS_DURATION_SEC;
		pendingStoreUndo = storeUndo;

		if (!canAnimate()) {
			finishImmediately(targetXZero, targetYZero, targetXScale, targetYScale, pendingStoreUndo);
			return;
		}
		OlyGeoFrameClockD.getInstance().register(frameListener);
	}

	void animatePanTo(double destXZero, double destYZero, boolean storeUndo) {
		if (DoubleUtil.isEqual(view.getXZero(), destXZero)
				&& DoubleUtil.isEqual(view.getYZero(), destYZero)) {
			stop();
			return;
		}
		view.getCanvasFeedback().clearHoverImmediate();

		stop();
		mode = MotionMode.EASE_PAN;
		startXZero = view.getXZero();
		startYZero = view.getYZero();
		startXScale = clampScale(view.getXscale());
		startYScale = clampScale(view.getYscale());
		targetXZero = destXZero;
		targetYZero = destYZero;
		targetXScale = startXScale;
		targetYScale = startYScale;
		startNanos = System.nanoTime();
		durationSec = EASE_PAN_DURATION_SEC;
		pendingStoreUndo = storeUndo;

		if (!canAnimate()) {
			finishImmediately(targetXZero, targetYZero, targetXScale, targetYScale, pendingStoreUndo);
			return;
		}
		OlyGeoFrameClockD.getInstance().register(frameListener);
	}

	private boolean canAnimate() {
		return view.isShowing() && !view.getApplication().isExporting();
	}

	private boolean step(long nowNanos, double dtSec) {
		if (mode == MotionMode.IDLE || !canAnimate()) {
			stop();
			return false;
		}
		switch (mode) {
			case WHEEL_ZOOM:
				return stepWheelZoom(dtSec);
			case EASE_ANCHORED_ZOOM:
				return stepAnchoredZoom(nowNanos);
			case EASE_HOME:
			case EASE_BOUNDS:
				return stepHomeOrBounds(nowNanos);
			case EASE_PAN:
				return stepPan(nowNanos);
			default:
				stop();
				return false;
		}
	}

	private boolean stepWheelZoom(double dtSec) {
		double curX = clampScale(view.getXscale());
		double logDiff = Math.log(targetXScale) - Math.log(curX);
		double rate = selectWheelSmoothRate(activePreciseWheel);
		double alpha = 1.0 - Math.exp(-dtSec * rate);
		double nextX = Math.exp(Math.log(curX) + logDiff * alpha);
		double nextY = clampScale(nextX * scaleRatio);
		double nextXZero = anchorScreenX - anchorWorldX * nextX;
		double nextYZero = anchorScreenY + anchorWorldY * nextY;

		if (Math.abs(Math.log(targetXScale / nextX)) < 0.001) {
			double finalXZero = anchorScreenX - anchorWorldX * targetXScale;
			double finalYZero = anchorScreenY + anchorWorldY * targetYScale;
			finishImmediately(finalXZero, finalYZero, targetXScale, targetYScale, false);
			return false;
		}
		applyCoordSystem(nextXZero, nextYZero, nextX, nextY);
		return true;
	}

	private boolean stepAnchoredZoom(long nowNanos) {
		double rawT = (nowNanos - startNanos) / 1_000_000_000.0 / durationSec;
		if (rawT >= 1.0) {
			double finalXZero = anchorScreenX - anchorWorldX * targetXScale;
			double finalYZero = anchorScreenY + anchorWorldY * targetYScale;
			finishImmediately(finalXZero, finalYZero, targetXScale, targetYScale, pendingStoreUndo);
			return false;
		}
		double p = easeOutCubic(rawT);
		double curX = interpolateLogScale(startXScale, targetXScale, p);
		double curY = clampScale(curX * scaleRatio);
		double curXZero = anchorScreenX - anchorWorldX * curX;
		double curYZero = anchorScreenY + anchorWorldY * curY;
		applyCoordSystem(curXZero, curYZero, curX, curY);
		return true;
	}

	private boolean stepHomeOrBounds(long nowNanos) {
		double rawT = (nowNanos - startNanos) / 1_000_000_000.0 / durationSec;
		if (rawT >= 1.0) {
			finishImmediately(targetXZero, targetYZero, targetXScale, targetYScale, pendingStoreUndo);
			return false;
		}
		double p = easeOutCubic(rawT);
		double curX = interpolateLogScale(startXScale, targetXScale, p);
		double curY = interpolateLogScale(startYScale, targetYScale, p);

		double originTx = Math.abs(targetXScale - startXScale) > 1e-6 * startXScale
				? (curX - startXScale) / (targetXScale - startXScale)
				: p;
		double originTy = Math.abs(targetYScale - startYScale) > 1e-6 * startYScale
				? (curY - startYScale) / (targetYScale - startYScale)
				: p;

		double curXZero = startXZero + (targetXZero - startXZero) * originTx;
		double curYZero = startYZero + (targetYZero - startYZero) * originTy;
		applyCoordSystem(curXZero, curYZero, curX, curY);
		return true;
	}

	private boolean stepPan(long nowNanos) {
		double rawT = (nowNanos - startNanos) / 1_000_000_000.0 / durationSec;
		if (rawT >= 1.0) {
			finishImmediately(targetXZero, targetYZero, targetXScale, targetYScale, pendingStoreUndo);
			return false;
		}
		double p = easeOutCubic(rawT);
		double curXZero = startXZero + (targetXZero - startXZero) * p;
		double curYZero = startYZero + (targetYZero - startYZero) * p;
		applyCoordSystem(curXZero, curYZero, startXScale, startYScale);
		return true;
	}

	private void applyCoordSystem(double xZero, double yZero, double xScale, double yScale) {
		view.setCoordSystem(xZero, yZero, xScale, yScale);
		EuclidianController controller = view.getEuclidianController();
		if (controller != null) {
			controller.notifyCoordSystemListeners();
		}
	}

	private void finishImmediately(
			double xZero, double yZero, double xScale, double yScale, boolean storeUndo) {
		stop();
		view.setCoordSystem(xZero, yZero, xScale, yScale);
		EuclidianController controller = view.getEuclidianController();
		if (controller != null) {
			controller.notifyZoomerStopped();
			controller.notifyCoordSystemListeners();
		}
		view.invalidateBackground();
		view.repaint();
		if (storeUndo) {
			view.getApplication().storeUndoInfo();
		}
	}

	private enum MotionMode {
		IDLE,
		WHEEL_ZOOM,
		EASE_ANCHORED_ZOOM,
		EASE_HOME,
		EASE_PAN,
		EASE_BOUNDS
	}
}
