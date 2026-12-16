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

import org.junit.jupiter.api.Test;

class OlyGeoSmoothScrollDTest {

	private static final double EPS = 1e-6;

	@Test
	void clampScrollTargetEnforcesValidViewportRange() {
		assertEquals(0.0, OlyGeoSmoothScrollD.clampScrollTarget(-40.0, 0, 1000, 300), EPS);
		assertEquals(240.0, OlyGeoSmoothScrollD.clampScrollTarget(240.0, 0, 1000, 300), EPS);
		assertEquals(700.0, OlyGeoSmoothScrollD.clampScrollTarget(950.0, 0, 1000, 300), EPS);
	}

	@Test
	void clampScrollTargetHandlesOversizedExtentAndNonFiniteInput() {
		assertEquals(0.0, OlyGeoSmoothScrollD.clampScrollTarget(120.0, 0, 200, 350), EPS);
		assertEquals(10.0, OlyGeoSmoothScrollD.clampScrollTarget(Double.NaN, 10, 500, 100), EPS);
		assertEquals(10.0,
				OlyGeoSmoothScrollD.clampScrollTarget(Double.NEGATIVE_INFINITY, 10, 500, 100), EPS);
		assertEquals(10.0,
				OlyGeoSmoothScrollD.clampScrollTarget(Double.POSITIVE_INFINITY, 10, 500, 100), EPS);
	}
}
