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

import java.awt.DisplayMode;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Timer;

import org.geogebra.common.util.debug.Log;

/**
 * Shared Swing EDT frame clock driving smooth camera motion, hover micro-motion,
 * UI hover/selection transitions, and smooth scrolling in lockstep at monitor refresh rate.
 */
public final class OlyGeoFrameClockD {

	private static final int DEFAULT_DELAY_MS = 8;
	private static final int MIN_REFRESH_HZ = 60;
	private static final int MAX_REFRESH_HZ = 144;
	private static final int MIN_DELAY_MS = 6;
	private static final int MAX_DELAY_MS = 16;
	private static final double MIN_DT_SEC = 0.001;
	private static final double MAX_DT_SEC = 0.05;

	private static final OlyGeoFrameClockD INSTANCE = new OlyGeoFrameClockD(detectDelayMs());

	private final List<FrameListener> listeners = new ArrayList<>();
	private final Timer timer;
	private long lastTickNanos;

	OlyGeoFrameClockD(int delayMs) {
		int safeDelay = Math.max(MIN_DELAY_MS, Math.min(MAX_DELAY_MS, delayMs));
		this.timer = new Timer(safeDelay, e -> tick());
		this.timer.setCoalesce(true);
		this.timer.setInitialDelay(0);
	}

	/**
	 * Returns the singleton frame clock shared across the desktop application.
	 *
	 * @return shared frame clock
	 */
	public static OlyGeoFrameClockD getInstance() {
		return INSTANCE;
	}

	/**
	 * Smoothly advances {@code current} towards {@code target} using exponential damping.
	 *
	 * @param current current scalar value
	 * @param target desired target value
	 * @param rate exponential decay rate in {@code 1/s}
	 * @param dtSec frame duration in seconds
	 * @param epsilon snap threshold when close to target
	 * @return next smoothed value
	 */
	public static double expApproach(
			double current, double target, double rate, double dtSec, double epsilon) {
		double diff = target - current;
		if (Math.abs(diff) <= epsilon) {
			return target;
		}
		return current + diff * (1.0 - Math.exp(-Math.max(0.0, dtSec) * rate));
	}

	static int computeDelayMs(int refreshRateHz) {
		if (refreshRateHz <= 0) {
			return DEFAULT_DELAY_MS;
		}
		int clampedHz = Math.max(MIN_REFRESH_HZ, Math.min(MAX_REFRESH_HZ, refreshRateHz));
		int rawDelay = (int) Math.round(1000.0 / clampedHz);
		return Math.max(MIN_DELAY_MS, Math.min(MAX_DELAY_MS, rawDelay));
	}

	static double clampDtSeconds(long deltaNanos) {
		if (deltaNanos <= 0L) {
			return MIN_DT_SEC;
		}
		double seconds = deltaNanos / 1_000_000_000.0;
		return Math.max(MIN_DT_SEC, Math.min(MAX_DT_SEC, seconds));
	}

	private static int detectDelayMs() {
		try {
			GraphicsEnvironment env = GraphicsEnvironment.getLocalGraphicsEnvironment();
			if (env.isHeadlessInstance()) {
				return DEFAULT_DELAY_MS;
			}
			int refreshHz = env.getDefaultScreenDevice().getDisplayMode().getRefreshRate();
			if (refreshHz == DisplayMode.REFRESH_RATE_UNKNOWN) {
				return DEFAULT_DELAY_MS;
			}
			return computeDelayMs(refreshHz);
		} catch (RuntimeException ex) {
			Log.debug("Using default frame clock delay: " + ex.getMessage());
			return DEFAULT_DELAY_MS;
		}
	}

	/**
	 * Registers an active animation listener and starts the shared clock if idle.
	 *
	 * @param listener frame callback
	 */
	public void register(FrameListener listener) {
		if (listener == null) {
			return;
		}
		if (!listeners.contains(listener)) {
			listeners.add(listener);
		}
		if (!timer.isRunning()) {
			lastTickNanos = System.nanoTime();
			timer.start();
		}
	}

	/**
	 * Removes an animation listener and stops the clock automatically when idle.
	 *
	 * @param listener frame callback
	 */
	public void unregister(FrameListener listener) {
		if (listener == null) {
			return;
		}
		listeners.remove(listener);
		if (listeners.isEmpty() && timer.isRunning()) {
			timer.stop();
		}
	}

	/**
	 * Returns whether the shared frame clock timer is currently running.
	 *
	 * @return {@code true} if active
	 */
	public boolean isRunning() {
		return timer.isRunning();
	}

	int getListenerCount() {
		return listeners.size();
	}

	int getDelayMs() {
		return timer.getDelay();
	}

	void stepForTest(long nowNanos) {
		if (lastTickNanos == 0L) {
			lastTickNanos = nowNanos - 8_000_000L;
		}
		double dt = clampDtSeconds(nowNanos - lastTickNanos);
		lastTickNanos = nowNanos;
		dispatchFrame(nowNanos, dt);
	}

	private void tick() {
		long now = System.nanoTime();
		double dt = clampDtSeconds(now - lastTickNanos);
		lastTickNanos = now;
		dispatchFrame(now, dt);
	}

	private void dispatchFrame(long nowNanos, double dtSec) {
		if (listeners.isEmpty()) {
			if (timer.isRunning()) {
				timer.stop();
			}
			return;
		}
		List<FrameListener> snapshot = new ArrayList<>(listeners);
		for (FrameListener listener : snapshot) {
			if (!listeners.contains(listener)) {
				continue;
			}
			boolean keep = listener.onFrame(nowNanos, dtSec);
			if (!keep) {
				listeners.remove(listener);
			}
		}
		if (listeners.isEmpty() && timer.isRunning()) {
			timer.stop();
		}
	}

	/**
	 * Listener invoked on the Swing EDT once per synchronized animation frame.
	 */
	@FunctionalInterface
	public interface FrameListener {

		/**
		 * Advances an animation by one frame.
		 *
		 * @param nowNanos current {@link System#nanoTime()} timestamp
		 * @param dtSec elapsed seconds clamped to {@code [0.001, 0.05]}
		 * @return {@code true} to continue receiving frames, or {@code false} to unregister
		 */
		boolean onFrame(long nowNanos, double dtSec);
	}
}
