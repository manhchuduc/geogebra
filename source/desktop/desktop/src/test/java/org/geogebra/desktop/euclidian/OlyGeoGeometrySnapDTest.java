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

import java.util.List;

import org.geogebra.desktop.euclidian.OlyGeoGeometrySnapD.Point2D;
import org.junit.jupiter.api.Test;

class OlyGeoGeometrySnapDTest {

	private static final double EPS = 1e-6;

	@Test
	void intersectLinesHandlesCrossingAndParallelLines() {
		Point2D hit = OlyGeoGeometrySnapD.intersectLines(1, 1, -3, 1, -1, -1);
		assertNotNull(hit);
		assertEquals(2.0, hit.x, EPS);
		assertEquals(1.0, hit.y, EPS);

		assertNull(OlyGeoGeometrySnapD.intersectLines(1, -2, 3, 2, -4, -1));
	}

	@Test
	void intersectLineCircleCoversSecantTangentAndMiss() {
		// x^2 + y^2 = 25 intersected by y = 3 -> (+/-4, 3)
		List<Point2D> secant = OlyGeoGeometrySnapD.intersectLineCircle(0, 1, -3, 0, 0, 5);
		assertEquals(2, secant.size());
		assertEquals(4.0, Math.abs(secant.get(0).x), EPS);
		assertEquals(3.0, secant.get(0).y, EPS);
		assertEquals(-secant.get(0).x, secant.get(1).x, EPS);

		// y = 5 tangent -> (0, 5)
		List<Point2D> tangent = OlyGeoGeometrySnapD.intersectLineCircle(0, 1, -5, 0, 0, 5);
		assertEquals(1, tangent.size());
		assertEquals(0.0, tangent.get(0).x, EPS);
		assertEquals(5.0, tangent.get(0).y, EPS);

		assertTrue(OlyGeoGeometrySnapD.intersectLineCircle(0, 1, -6, 0, 0, 5).isEmpty());
	}

	@Test
	void intersectCirclesCoversTwoOneAndZeroIntersections() {
		// (x)^2 + y^2 = 25 and (x-6)^2 + y^2 = 25 -> x = 3, y = +/-4
		List<Point2D> hits = OlyGeoGeometrySnapD.intersectCircles(0, 0, 5, 6, 0, 5);
		assertEquals(2, hits.size());
		assertEquals(3.0, hits.get(0).x, EPS);
		assertEquals(4.0, Math.abs(hits.get(0).y), EPS);

		// External tangency at (3, 0)
		List<Point2D> tangent = OlyGeoGeometrySnapD.intersectCircles(0, 0, 3, 5, 0, 2);
		assertEquals(1, tangent.size());
		assertEquals(3.0, tangent.get(0).x, EPS);
		assertEquals(0.0, tangent.get(0).y, EPS);

		// Disjoint circles
		assertTrue(OlyGeoGeometrySnapD.intersectCircles(0, 0, 1, 5, 0, 1).isEmpty());
	}

	@Test
	void closestPointsOnPrimitivesClampCorrectly() {
		Point2D segMid = OlyGeoGeometrySnapD.closestPointOnSegment(0, 0, 10, 0, 4, 3);
		assertEquals(4.0, segMid.x, EPS);
		assertEquals(0.0, segMid.y, EPS);

		Point2D segClamp = OlyGeoGeometrySnapD.closestPointOnSegment(0, 0, 10, 0, 15, 2);
		assertEquals(10.0, segClamp.x, EPS);
		assertEquals(0.0, segClamp.y, EPS);

		Point2D rayClamp = OlyGeoGeometrySnapD.closestPointOnRay(2, 3, 1, 0, -5, 10);
		assertEquals(2.0, rayClamp.x, EPS);
		assertEquals(3.0, rayClamp.y, EPS);

		Point2D circleProj = OlyGeoGeometrySnapD.closestPointOnCircle(1, 2, 5, 1, 12);
		assertEquals(1.0, circleProj.x, EPS);
		assertEquals(7.0, circleProj.y, EPS);
	}

	@Test
	void tangentsReflectionsAndClippingAreAnalyticallyExact() {
		// External point (5, 0) to unit circle at origin: radius dot (tp - center) == r^2
		List<Point2D> tangents = OlyGeoGeometrySnapD.computeCircleTangents(5, 0, 0, 0, 3);
		assertEquals(2, tangents.size());
		for (Point2D tp : tangents) {
			assertEquals(3.0, Math.hypot(tp.x, tp.y), EPS);
			assertEquals(0.0, tp.x * (tp.x - 5.0) + tp.y * tp.y, EPS);
		}
		assertTrue(OlyGeoGeometrySnapD.computeCircleTangents(1, 0, 0, 0, 3).isEmpty());

		// Reflect (3, 1) across x - y = 0 -> (1, 3)
		Point2D refLine = OlyGeoGeometrySnapD.reflectPointAcrossLine(3, 1, 1, -1, 0);
		assertNotNull(refLine);
		assertEquals(1.0, refLine.x, EPS);
		assertEquals(3.0, refLine.y, EPS);

		// Reflect (1, 2) across (4, 5) -> (7, 8)
		Point2D refPt = OlyGeoGeometrySnapD.reflectPointAcrossPoint(1, 2, 4, 5);
		assertEquals(7.0, refPt.x, EPS);
		assertEquals(8.0, refPt.y, EPS);

		// Clip x - y = 0 against [0, 10] x [0, 10]
		double[] clipped = OlyGeoGeometrySnapD.clipLineToRect(1, -1, 0, 0, 0, 10, 10);
		assertNotNull(clipped);
		assertEquals(10.0 * Math.sqrt(2.0),
				Math.hypot(clipped[2] - clipped[0], clipped[3] - clipped[1]), 1e-4);
		assertNull(OlyGeoGeometrySnapD.clipLineToRect(0, 1, -20, 0, 0, 10, 10));
	}

	@Test
	void intersectLineConicCoversEllipseParabolaTangentAndMiss() {
		// Ellipse x^2/9 + y^2/4 = 1 => 4x^2 + 9y^2 - 36 = 0 => matrix [4, 9, -36, 0, 0, 0]
		double[] ellipse = { 4.0, 9.0, -36.0, 0.0, 0.0, 0.0 };
		List<Point2D> ellHits = OlyGeoGeometrySnapD.intersectLineConic(0.0, 1.0, 0.0, ellipse);
		assertEquals(2, ellHits.size());
		assertEquals(3.0, Math.abs(ellHits.get(0).x), EPS);
		assertEquals(0.0, ellHits.get(0).y, EPS);
		assertEquals(-ellHits.get(0).x, ellHits.get(1).x, EPS);

		// Parabola x^2 - y = 0 => matrix [1, 0, 0, 0, 0, -0.5]
		double[] parabola = { 1.0, 0.0, 0.0, 0.0, 0.0, -0.5 };
		// Vertical line x = 2 (degenerate q2 == 0 linear case) -> (2, 4)
		List<Point2D> linearHit = OlyGeoGeometrySnapD.intersectLineConic(1.0, 0.0, -2.0, parabola);
		assertEquals(1, linearHit.size());
		assertEquals(2.0, linearHit.get(0).x, EPS);
		assertEquals(4.0, linearHit.get(0).y, EPS);

		// Tangent line y = 0 -> (0, 0)
		List<Point2D> tangent = OlyGeoGeometrySnapD.intersectLineConic(0.0, 1.0, 0.0, parabola);
		assertEquals(1, tangent.size());
		assertEquals(0.0, tangent.get(0).x, EPS);
		assertEquals(0.0, tangent.get(0).y, EPS);

		// Miss line y = -1
		assertTrue(OlyGeoGeometrySnapD.intersectLineConic(0.0, 1.0, 1.0, parabola).isEmpty());
	}

	@Test
	void deduplicatePointsCollapsesDuplicatesAndPreservesDistinctPoints() {
		List<Point2D> input = List.of(
				new Point2D(1.0, 2.0),
				new Point2D(1.0 + 1e-6, 2.0 - 1e-6),
				new Point2D(1.05, 2.0),
				new Point2D(Double.NaN, 0.0));
		List<Point2D> unique = OlyGeoGeometrySnapD.deduplicatePoints(input, 1e-4);
		assertEquals(2, unique.size());
		assertEquals(1.0, unique.get(0).x, EPS);
		assertEquals(1.05, unique.get(1).x, EPS);
	}
}
