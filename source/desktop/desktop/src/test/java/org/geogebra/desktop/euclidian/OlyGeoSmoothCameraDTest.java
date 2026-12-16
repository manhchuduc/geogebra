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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geogebra.common.euclidian.EuclidianView;
import org.junit.jupiter.api.Test;

class OlyGeoSmoothCameraDTest {

	private static final double EPS = 1e-6;

	@Test
	void easeOutCubicIsMonotonicWithExactEndpoints() {
		assertEquals(0.0, OlyGeoSmoothCameraD.easeOutCubic(-0.5), EPS);
		assertEquals(0.0, OlyGeoSmoothCameraD.easeOutCubic(0.0), EPS);
		assertEquals(0.875, OlyGeoSmoothCameraD.easeOutCubic(0.5), EPS);
		assertEquals(1.0, OlyGeoSmoothCameraD.easeOutCubic(1.0), EPS);
		assertEquals(1.0, OlyGeoSmoothCameraD.easeOutCubic(1.5), EPS);

		double prev = 0.0;
		for (int i = 1; i <= 20; i++) {
			double cur = OlyGeoSmoothCameraD.easeOutCubic(i / 20.0);
			assertTrue(cur >= prev);
			prev = cur;
		}
	}

	@Test
	void clampScaleProtectsBoundsAndNonFiniteValues() {
		assertEquals(EuclidianView.SCALE_STANDARD, OlyGeoSmoothCameraD.clampScale(Double.NaN), EPS);
		assertEquals(EuclidianView.SCALE_STANDARD, OlyGeoSmoothCameraD.clampScale(-10.0), EPS);
		assertEquals(OlyGeoSmoothCameraD.MIN_SCALE, OlyGeoSmoothCameraD.clampScale(1e-8), EPS);
		assertEquals(OlyGeoSmoothCameraD.MAX_SCALE, OlyGeoSmoothCameraD.clampScale(1e9), EPS);
		assertEquals(125.0, OlyGeoSmoothCameraD.clampScale(125.0), EPS);
	}

	@Test
	void logScaleInterpolationHitsGeometricMidpointAndPinsCursorAnchor() {
		assertEquals(50.0, OlyGeoSmoothCameraD.interpolateLogScale(50.0, 200.0, 0.0), EPS);
		assertEquals(100.0, OlyGeoSmoothCameraD.interpolateLogScale(50.0, 200.0, 0.5), EPS);
		assertEquals(200.0, OlyGeoSmoothCameraD.interpolateLogScale(50.0, 200.0, 1.0), EPS);

		double anchorScreenX = 412.0;
		double anchorScreenY = 285.0;
		double worldX = 3.25;
		double worldY = -1.75;
		for (double t = 0.0; t <= 1.0; t += 0.25) {
			double scale = OlyGeoSmoothCameraD.interpolateLogScale(50.0, 180.0, t);
			double xZero = anchorScreenX - worldX * scale;
			double yZero = anchorScreenY + worldY * scale;
			assertEquals(anchorScreenX, xZero + worldX * scale, EPS);
			assertEquals(anchorScreenY, yZero - worldY * scale, EPS);
		}
	}

	@Test
	void selectWheelSmoothRateSeparatesDiscreteWheelAndTrackpad() {
		assertEquals(OlyGeoSmoothCameraD.WHEEL_SMOOTH_RATE,
				OlyGeoSmoothCameraD.selectWheelSmoothRate(false), EPS);
		assertEquals(OlyGeoSmoothCameraD.TRACKPAD_SMOOTH_RATE,
				OlyGeoSmoothCameraD.selectWheelSmoothRate(true), EPS);
		assertTrue(OlyGeoSmoothCameraD.selectWheelSmoothRate(true)
				> OlyGeoSmoothCameraD.selectWheelSmoothRate(false));
	}

	@Test
	void computeTargetCoordSystemForBoundsMapsWorldBoundsAccurately() {
		assertNull(OlyGeoSmoothCameraD.computeTargetCoordSystemForBounds(
				5.0, 5.0, 0.0, 10.0, 800, 600, 0));
		assertNull(OlyGeoSmoothCameraD.computeTargetCoordSystemForBounds(
				-5.0, 5.0, 2.0, 2.0, 800, 600, 0));
		assertNull(OlyGeoSmoothCameraD.computeTargetCoordSystemForBounds(
				-5.0, 5.0, -5.0, 5.0, 0, 600, 0));

		double[] dest = OlyGeoSmoothCameraD.computeTargetCoordSystemForBounds(
				-4.0, 6.0, -3.0, 9.0, 1000, 600, 20);
		assertNotNull(dest);
		assertEquals(100.0, dest[2], EPS);
		assertEquals(50.0, dest[3], EPS);
		assertEquals(420.0, dest[0], EPS);
		assertEquals(450.0, dest[1], EPS);
	}
}
