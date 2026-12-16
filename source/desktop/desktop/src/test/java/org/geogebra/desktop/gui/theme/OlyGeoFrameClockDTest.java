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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class OlyGeoFrameClockDTest {

	private static final double EPS = 1e-6;

	@Test
	void computeDelayMsMatchesAndClampsRefreshRates() {
		assertEquals(8, OlyGeoFrameClockD.computeDelayMs(0));
		assertEquals(8, OlyGeoFrameClockD.computeDelayMs(-60));
		assertEquals(16, OlyGeoFrameClockD.computeDelayMs(60));
		assertEquals(8, OlyGeoFrameClockD.computeDelayMs(120));
		assertEquals(7, OlyGeoFrameClockD.computeDelayMs(144));
		assertEquals(7, OlyGeoFrameClockD.computeDelayMs(240));
		assertEquals(6, new OlyGeoFrameClockD(2).getDelayMs());
	}

	@Test
	void clampDtSecondsBoundsStepDeltaForSmoothPhysics() {
		assertEquals(0.001, OlyGeoFrameClockD.clampDtSeconds(-100L), EPS);
		assertEquals(0.001, OlyGeoFrameClockD.clampDtSeconds(0L), EPS);
		assertEquals(0.016, OlyGeoFrameClockD.clampDtSeconds(16_000_000L), EPS);
		assertEquals(0.05, OlyGeoFrameClockD.clampDtSeconds(500_000_000L), EPS);
	}

	@Test
	void expApproachConvergesMonotonicallyAndSnapsWithinEpsilon() {
		assertEquals(1.0, OlyGeoFrameClockD.expApproach(0.996, 1.0, 20.0, 0.016, 0.005), EPS);

		double val = 0.0;
		for (int i = 0; i < 30; i++) {
			double next = OlyGeoFrameClockD.expApproach(val, 1.0, 22.0, 0.016, 0.005);
			assertTrue(next >= val && next <= 1.0);
			val = next;
		}
		assertEquals(1.0, val, EPS);
	}

	@Test
	void registerUnregisterLifecycleAutoStopsWhenIdle() {
		OlyGeoFrameClockD clock = new OlyGeoFrameClockD(8);
		assertEquals(8, clock.getDelayMs());

		AtomicInteger calls = new AtomicInteger();
		AtomicBoolean keepRunning = new AtomicBoolean(true);
		OlyGeoFrameClockD.FrameListener listener = (now, dt) -> {
			calls.incrementAndGet();
			return keepRunning.get();
		};

		try {
			clock.register(listener);
			assertEquals(1, clock.getListenerCount());
			clock.stepForTest(1_000_000_000L);
			assertEquals(1, calls.get());

			keepRunning.set(false);
			clock.stepForTest(1_008_000_000L);
			assertEquals(2, calls.get());
			assertEquals(0, clock.getListenerCount());
			assertFalse(clock.isRunning());
		} finally {
			clock.unregister(listener);
		}
	}

	@Test
	void repeatedRegisterUnregisterAndOffEdtImmediateRequestStopCleanly() {
		OlyGeoFrameClockD clock = new OlyGeoFrameClockD(8);
		OlyGeoFrameClockD.FrameListener listener = (now, dt) -> true;
		try {
			clock.requestImmediateFrame();
			assertFalse(clock.isRunning());

			clock.register(listener);
			assertTrue(clock.isRunning());
			clock.requestImmediateFrame();
			clock.unregister(listener);
			assertFalse(clock.isRunning());

			clock.register(listener);
			assertTrue(clock.isRunning());
			clock.unregister(listener);
			assertFalse(clock.isRunning());
			assertEquals(0, clock.getListenerCount());
		} finally {
			clock.unregister(listener);
		}
	}
}
