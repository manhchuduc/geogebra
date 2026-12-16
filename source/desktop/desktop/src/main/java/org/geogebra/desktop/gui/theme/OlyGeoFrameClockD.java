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
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

import javax.swing.SwingUtilities;

import org.geogebra.common.util.debug.Log;

/**
 * Shared Swing EDT frame clock driving smooth camera motion, hover micro-motion,
 * UI hover/selection transitions, creation effects, and smooth scrolling at monitor refresh rate.
 */
public final class OlyGeoFrameClockD {

	private static final int DEFAULT_DELAY_MS = 8;
	private static final int DEFAULT_REFRESH_HZ = 120;
	private static final int MIN_REFRESH_HZ = 60;
	private static final int MAX_REFRESH_HZ = 144;
	private static final int MIN_DELAY_MS = 6;
	private static final int MAX_DELAY_MS = 16;
	private static final double MIN_DT_SEC = 0.001;
	private static final double MAX_DT_SEC = 0.05;
	private static final boolean IS_WINDOWS =
			System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");

	private static final OlyGeoFrameClockD INSTANCE = createDefaultInstance();

	private final Object lock = new Object();
	private final List<FrameListener> listeners = new ArrayList<>();
	private final AtomicBoolean frameQueued = new AtomicBoolean(false);
	private final int delayMs;
	private final long frameIntervalNanos;

	private long lastTickNanos;
	private volatile boolean running;
	private long generation;
	private Thread pacerThread;
	private Thread winTimerResThread;

	OlyGeoFrameClockD(int delayMs) {
		int safeDelay = Math.max(MIN_DELAY_MS, Math.min(MAX_DELAY_MS, delayMs));
		this.delayMs = safeDelay;
		this.frameIntervalNanos = safeDelay * 1_000_000L;
	}

	private OlyGeoFrameClockD(int delayMs, long frameIntervalNanos) {
		this.delayMs = Math.max(MIN_DELAY_MS, Math.min(MAX_DELAY_MS, delayMs));
		this.frameIntervalNanos = Math.max(4_000_000L, frameIntervalNanos);
	}

	private static OlyGeoFrameClockD createDefaultInstance() {
		int hz = detectRefreshHz();
		long intervalNanos = Math.round(1_000_000_000.0 / hz);
		return new OlyGeoFrameClockD(computeDelayMs(hz), intervalNanos);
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

	private static int detectRefreshHz() {
		try {
			GraphicsEnvironment env = GraphicsEnvironment.getLocalGraphicsEnvironment();
			if (env.isHeadlessInstance()) {
				return DEFAULT_REFRESH_HZ;
			}
			int refreshHz = env.getDefaultScreenDevice().getDisplayMode().getRefreshRate();
			if (refreshHz == DisplayMode.REFRESH_RATE_UNKNOWN || refreshHz <= 0) {
				return DEFAULT_REFRESH_HZ;
			}
			return Math.max(MIN_REFRESH_HZ, Math.min(MAX_REFRESH_HZ, refreshHz));
		} catch (RuntimeException ex) {
			Log.debug("Using default frame clock refresh rate: " + ex.getMessage());
			return DEFAULT_REFRESH_HZ;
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
		synchronized (lock) {
			if (!listeners.contains(listener)) {
				listeners.add(listener);
			}
			if (!running) {
				startClockLocked();
			}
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
		synchronized (lock) {
			listeners.remove(listener);
			if (listeners.isEmpty() && running) {
				stopClockLocked();
			}
		}
	}

	/**
	 * Requests an immediate coalesced EDT frame kick when already running on the EDT.
	 */
	public void requestImmediateFrame() {
		if (running
				&& SwingUtilities.isEventDispatchThread()
				&& frameQueued.compareAndSet(false, true)) {
			SwingUtilities.invokeLater(this::edtTick);
		}
	}

	/**
	 * Returns whether the shared frame clock is currently active.
	 *
	 * @return {@code true} if active
	 */
	public boolean isRunning() {
		return running;
	}

	int getListenerCount() {
		synchronized (lock) {
			return listeners.size();
		}
	}

	int getDelayMs() {
		return delayMs;
	}

	void stepForTest(long nowNanos) {
		double dt;
		synchronized (lock) {
			if (lastTickNanos == 0L) {
				lastTickNanos = nowNanos - 8_000_000L;
			}
			dt = clampDtSeconds(nowNanos - lastTickNanos);
			lastTickNanos = nowNanos;
		}
		dispatchFrame(nowNanos, dt);
	}

	private void startClockLocked() {
		running = true;
		long gen = ++generation;
		lastTickNanos = System.nanoTime() - frameIntervalNanos;
		startWindowsTimerResolutionThreadLocked();
		Thread worker = new Thread(() -> runPacerLoop(gen), "OlyGeo-FrameClock");
		worker.setDaemon(true);
		worker.setPriority(Math.min(Thread.MAX_PRIORITY, Thread.NORM_PRIORITY + 1));
		pacerThread = worker;
		worker.start();
	}

	private void stopClockLocked() {
		running = false;
		generation++;
		if (pacerThread != null) {
			LockSupport.unpark(pacerThread);
			pacerThread = null;
		}
		if (winTimerResThread != null) {
			winTimerResThread.interrupt();
			winTimerResThread = null;
		}
	}

	private void startWindowsTimerResolutionThreadLocked() {
		if (!IS_WINDOWS || winTimerResThread != null) {
			return;
		}
		Thread resThread = new Thread(() -> {
			try {
				while (running) {
					// OpenJDK activates timeBeginPeriod(1) for Windows sleeps not divisible by 10ms.
					Thread.sleep(Integer.MAX_VALUE);
				}
			} catch (InterruptedException ignored) {
				Thread.currentThread().interrupt();
			}
		}, "OlyGeo-WinTimerRes");
		resThread.setDaemon(true);
		winTimerResThread = resThread;
		resThread.start();
	}

	private void runPacerLoop(long gen) {
		long nextDeadline = System.nanoTime() + frameIntervalNanos;
		while (running && generation == gen) {
			long remaining = nextDeadline - System.nanoTime();
			if (remaining > 0L) {
				LockSupport.parkNanos(remaining);
				continue;
			}
			if (!running || generation != gen) {
				break;
			}
			long now = System.nanoTime();
			nextDeadline += frameIntervalNanos;
			if (now - nextDeadline > frameIntervalNanos * 2L) {
				nextDeadline = now + frameIntervalNanos;
			}
			if (frameQueued.compareAndSet(false, true)) {
				SwingUtilities.invokeLater(this::edtTick);
			}
		}
	}

	private void edtTick() {
		try {
			long now = System.nanoTime();
			double dt;
			synchronized (lock) {
				if (!running || listeners.isEmpty()) {
					if (running) {
						stopClockLocked();
					}
					return;
				}
				dt = clampDtSeconds(now - lastTickNanos);
				lastTickNanos = now;
			}
			dispatchFrame(now, dt);
		} finally {
			frameQueued.set(false);
		}
	}

	private void dispatchFrame(long nowNanos, double dtSec) {
		List<FrameListener> snapshot;
		synchronized (lock) {
			if (listeners.isEmpty()) {
				if (running) {
					stopClockLocked();
				}
				return;
			}
			snapshot = new ArrayList<>(listeners);
		}

		for (FrameListener listener : snapshot) {
			boolean registered;
			synchronized (lock) {
				registered = listeners.contains(listener);
			}
			if (!registered) {
				continue;
			}
			boolean keep = listener.onFrame(nowNanos, dtSec);
			if (!keep) {
				synchronized (lock) {
					listeners.remove(listener);
				}
			}
		}

		synchronized (lock) {
			if (listeners.isEmpty() && running) {
				stopClockLocked();
			}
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
