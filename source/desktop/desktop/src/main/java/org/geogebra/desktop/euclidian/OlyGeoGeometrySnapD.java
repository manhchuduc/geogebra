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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.geogebra.common.kernel.geos.GeoLine;
import org.geogebra.common.kernel.geos.GeoRay;
import org.geogebra.common.kernel.geos.GeoSegment;
import org.geogebra.common.kernel.matrix.Coords;

/**
 * Pure 2D analytic geometry helpers for olyGeo hover snapping,
 * intersection detection, and live construction preview shapes.
 */
public final class OlyGeoGeometrySnapD {

	private static final double EPS = 1e-9;

	/**
	 * Immutable 2D coordinate pair.
	 */
	public static final class Point2D {
		public final double x;
		public final double y;

		/**
		 * @param x x coordinate
		 * @param y y coordinate
		 */
		public Point2D(double x, double y) {
			this.x = x;
			this.y = y;
		}
	}

	private OlyGeoGeometrySnapD() {
	}

	/**
	 * Clips an infinite line {@code a*x + b*y + c = 0} against an axis-aligned rectangle.
	 *
	 * @return {@code {x1, y1, x2, y2}} or null when outside bounds
	 */
	public static double[] clipLineToRect(
			double a, double b, double c,
			double minX, double minY, double maxX, double maxY) {
		double norm = Math.hypot(a, b);
		if (norm < 1e-12 || maxX < minX || maxY < minY) {
			return null;
		}
		List<Point2D> hits = new ArrayList<>(4);
		double pad = 1e-6;
		if (Math.abs(b) > 1e-12) {
			double yLeft = (-c - a * minX) / b;
			if (yLeft >= minY - pad && yLeft <= maxY + pad) {
				hits.add(new Point2D(minX, yLeft));
			}
			double yRight = (-c - a * maxX) / b;
			if (yRight >= minY - pad && yRight <= maxY + pad) {
				hits.add(new Point2D(maxX, yRight));
			}
		}
		if (Math.abs(a) > 1e-12) {
			double xTop = (-c - b * minY) / a;
			if (xTop >= minX - pad && xTop <= maxX + pad) {
				hits.add(new Point2D(xTop, minY));
			}
			double xBot = (-c - b * maxY) / a;
			if (xBot >= minX - pad && xBot <= maxX + pad) {
				hits.add(new Point2D(xBot, maxY));
			}
		}
		if (hits.size() < 2) {
			return null;
		}
		Point2D bestA = hits.get(0);
		Point2D bestB = hits.get(1);
		double bestDistSq = -1;
		for (int i = 0; i < hits.size(); i++) {
			for (int j = i + 1; j < hits.size(); j++) {
				Point2D p1 = hits.get(i);
				Point2D p2 = hits.get(j);
				double dx = p2.x - p1.x;
				double dy = p2.y - p1.y;
				double dSq = dx * dx + dy * dy;
				if (dSq > bestDistSq) {
					bestDistSq = dSq;
					bestA = p1;
					bestB = p2;
				}
			}
		}
		if (bestDistSq < 1e-12) {
			return null;
		}
		return new double[] { bestA.x, bestA.y, bestB.x, bestB.y };
	}

	/**
	 * Orthogonal projection of {@code (px, py)} onto {@code a*x + b*y + c = 0}.
	 */
	public static Point2D closestPointOnLine(
			double a, double b, double c, double px, double py) {
		double denom = a * a + b * b;
		if (denom < 1e-18) {
			return null;
		}
		double t = (a * px + b * py + c) / denom;
		return new Point2D(px - a * t, py - b * t);
	}

	/**
	 * Closest point on finite segment {@code (x1, y1)-(x2, y2)}.
	 */
	public static Point2D closestPointOnSegment(
			double x1, double y1, double x2, double y2, double px, double py) {
		double dx = x2 - x1;
		double dy = y2 - y1;
		double lenSq = dx * dx + dy * dy;
		if (lenSq < 1e-18) {
			return new Point2D(x1, y1);
		}
		double t = Math.max(0.0, Math.min(1.0, ((px - x1) * dx + (py - y1) * dy) / lenSq));
		return new Point2D(x1 + t * dx, y1 + t * dy);
	}

	/**
	 * Closest point on ray starting at {@code (ox, oy)} in direction {@code (dx, dy)}.
	 */
	public static Point2D closestPointOnRay(
			double ox, double oy, double dx, double dy, double px, double py) {
		double lenSq = dx * dx + dy * dy;
		if (lenSq < 1e-18) {
			return new Point2D(ox, oy);
		}
		double t = Math.max(0.0, ((px - ox) * dx + (py - oy) * dy) / lenSq);
		return new Point2D(ox + t * dx, oy + t * dy);
	}

	/**
	 * Closest point on circle {@code (cx, cy, r)}.
	 */
	public static Point2D closestPointOnCircle(
			double cx, double cy, double r, double px, double py) {
		if (r <= 1e-12) {
			return new Point2D(cx, cy);
		}
		double dx = px - cx;
		double dy = py - cy;
		double dist = Math.hypot(dx, dy);
		if (dist < 1e-12) {
			return new Point2D(cx + r, cy);
		}
		return new Point2D(cx + dx / dist * r, cy + dy / dist * r);
	}

	/**
	 * Intersection of two lines {@code a1*x + b1*y + c1 = 0} and {@code a2*x + b2*y + c2 = 0}.
	 */
	public static Point2D intersectLines(
			double a1, double b1, double c1, double a2, double b2, double c2) {
		double n1 = Math.hypot(a1, b1);
		double n2 = Math.hypot(a2, b2);
		double det = a1 * b2 - a2 * b1;
		if (n1 < 1e-12 || n2 < 1e-12 || Math.abs(det) <= EPS * n1 * n2) {
			return null;
		}
		return new Point2D((b1 * c2 - b2 * c1) / det, (c1 * a2 - c2 * a1) / det);
	}

	/**
	 * Intersections between infinite line {@code a*x + b*y + c = 0} and circle {@code (cx, cy, r)}.
	 */
	public static List<Point2D> intersectLineCircle(
			double a, double b, double c, double cx, double cy, double r) {
		double norm = Math.hypot(a, b);
		if (norm < 1e-12 || r < 0) {
			return Collections.emptyList();
		}
		Point2D foot = closestPointOnLine(a, b, c, cx, cy);
		if (foot == null) {
			return Collections.emptyList();
		}
		double dist = Math.hypot(foot.x - cx, foot.y - cy);
		if (dist > r + EPS) {
			return Collections.emptyList();
		}
		if (Math.abs(dist - r) <= EPS) {
			return Collections.singletonList(foot);
		}
		double h = Math.sqrt(Math.max(0.0, r * r - dist * dist));
		double ux = -b / norm;
		double uy = a / norm;
		List<Point2D> result = new ArrayList<>(2);
		result.add(new Point2D(foot.x + ux * h, foot.y + uy * h));
		result.add(new Point2D(foot.x - ux * h, foot.y - uy * h));
		return result;
	}

	/**
	 * Intersections between circles {@code (c1x, c1y, r1)} and {@code (c2x, c2y, r2)}.
	 */
	public static List<Point2D> intersectCircles(
			double c1x, double c1y, double r1, double c2x, double c2y, double r2) {
		if (r1 < 0 || r2 < 0) {
			return Collections.emptyList();
		}
		double dx = c2x - c1x;
		double dy = c2y - c1y;
		double dist = Math.hypot(dx, dy);
		if (dist < 1e-12 || dist > r1 + r2 + EPS || dist < Math.abs(r1 - r2) - EPS) {
			return Collections.emptyList();
		}
		double aDist = (r1 * r1 - r2 * r2 + dist * dist) / (2.0 * dist);
		double px = c1x + aDist * dx / dist;
		double py = c1y + aDist * dy / dist;
		double hSq = Math.max(0.0, r1 * r1 - aDist * aDist);
		if (hSq <= 1e-14) {
			return Collections.singletonList(new Point2D(px, py));
		}
		double h = Math.sqrt(hSq);
		double rx = -dy * h / dist;
		double ry = dx * h / dist;
		List<Point2D> result = new ArrayList<>(2);
		result.add(new Point2D(px + rx, py + ry));
		result.add(new Point2D(px - rx, py - ry));
		return result;
	}

	/**
	 * Intersections between infinite line {@code a*x + b*y + c = 0} and general conic
	 * with GeoGebra flat matrix {@code [A, C, F, B, D, E]} representing
	 * {@code A*x^2 + 2*B*x*y + C*y^2 + 2*D*x + 2*E*y + F = 0}.
	 */
	public static List<Point2D> intersectLineConic(
			double a, double b, double c, double[] matrix6) {
		if (matrix6 == null || matrix6.length < 6) {
			return Collections.emptyList();
		}
		double norm = Math.hypot(a, b);
		if (norm < 1e-12) {
			return Collections.emptyList();
		}
		double a0 = a / norm;
		double b0 = b / norm;
		double c0 = c / norm;
		double x0 = -a0 * c0;
		double y0 = -b0 * c0;
		double ux = -b0;
		double uy = a0;

		double ca = matrix6[0];
		double cc = matrix6[1];
		double cf = matrix6[2];
		double cb = matrix6[3];
		double cd = matrix6[4];
		double ce = matrix6[5];

		double q2 = ca * ux * ux + 2.0 * cb * ux * uy + cc * uy * uy;
		double q1 = 2.0 * (ca * x0 * ux + cb * (x0 * uy + y0 * ux)
				+ cc * y0 * uy + cd * ux + ce * uy);
		double q0 = ca * x0 * x0 + 2.0 * cb * x0 * y0 + cc * y0 * y0
				+ 2.0 * cd * x0 + 2.0 * ce * y0 + cf;

		double coeffScale = Math.max(1.0,
				Math.abs(ca) + Math.abs(cb) + Math.abs(cc)
						+ Math.abs(cd) + Math.abs(ce) + Math.abs(cf));
		if (Math.abs(q2) <= 1e-12 * coeffScale) {
			if (Math.abs(q1) <= 1e-12 * coeffScale) {
				return Collections.emptyList();
			}
			double t = -q0 / q1;
			return Collections.singletonList(new Point2D(x0 + ux * t, y0 + uy * t));
		}

		double disc = q1 * q1 - 4.0 * q2 * q0;
		double discTol = 1e-9 * Math.max(1.0, q1 * q1 + Math.abs(4.0 * q2 * q0));
		if (disc < -discTol) {
			return Collections.emptyList();
		}
		if (disc <= discTol) {
			double t = -q1 / (2.0 * q2);
			return Collections.singletonList(new Point2D(x0 + ux * t, y0 + uy * t));
		}
		double sqrtDisc = Math.sqrt(disc);
		double t1 = (-q1 - sqrtDisc) / (2.0 * q2);
		double t2 = (-q1 + sqrtDisc) / (2.0 * q2);
		List<Point2D> result = new ArrayList<>(2);
		result.add(new Point2D(x0 + ux * t1, y0 + uy * t1));
		result.add(new Point2D(x0 + ux * t2, y0 + uy * t2));
		return result;
	}

	/**
	 * Returns points filtered to merge duplicates within Euclidean distance {@code tol}.
	 */
	public static List<Point2D> deduplicatePoints(List<Point2D> points, double tol) {
		if (points == null || points.isEmpty()) {
			return Collections.emptyList();
		}
		double safeTol = Math.max(0.0, tol);
		double tolSq = safeTol * safeTol;
		List<Point2D> unique = new ArrayList<>(points.size());
		for (Point2D candidate : points) {
			if (candidate == null || !Double.isFinite(candidate.x) || !Double.isFinite(candidate.y)) {
				continue;
			}
			boolean duplicate = false;
			for (Point2D existing : unique) {
				double dx = candidate.x - existing.x;
				double dy = candidate.y - existing.y;
				if (dx * dx + dy * dy <= tolSq) {
					duplicate = true;
					break;
				}
			}
			if (!duplicate) {
				unique.add(candidate);
			}
		}
		return unique;
	}

	/**
	 * Checks whether world coordinates {@code (wx, wy)} lie on finite segment/ray bounds.
	 */
	public static boolean isPointOnSegmentOrRay(GeoLine line, double wx, double wy) {
		if (line instanceof GeoSegment seg) {
			Coords start = seg.getStartInhomCoords();
			Coords end = seg.getEndInhomCoords();
			double dx = end.getX() - start.getX();
			double dy = end.getY() - start.getY();
			double lenSq = dx * dx + dy * dy;
			double dot = (wx - start.getX()) * dx + (wy - start.getY()) * dy;
			double tol = 1e-5 * Math.max(1.0, Math.sqrt(lenSq));
			return dot >= -tol && dot <= lenSq + tol;
		}
		if (line instanceof GeoRay ray) {
			Coords start = ray.getStartInhomCoords();
			double[] dir = new double[3];
			ray.getDirection(dir);
			double dx = dir[0];
			double dy = dir[1];
			double norm = Math.hypot(dx, dy);
			double dot = (wx - start.getX()) * dx + (wy - start.getY()) * dy;
			double tol = 1e-5 * Math.max(1.0, norm);
			return dot >= -tol;
		}
		return true;
	}

	/**
	 * Computes tangent touch points from external/boundary point {@code (px, py)} to circle {@code (cx, cy, r)}.
	 */
	public static List<Point2D> computeCircleTangents(
			double px, double py, double cx, double cy, double r) {
		if (r <= 1e-12) {
			return Collections.emptyList();
		}
		double dx = px - cx;
		double dy = py - cy;
		double dSq = dx * dx + dy * dy;
		double rSq = r * r;
		if (dSq < rSq - EPS * Math.max(1.0, rSq)) {
			return Collections.emptyList();
		}
		if (Math.abs(Math.sqrt(dSq) - r) <= 1e-6) {
			return Collections.singletonList(closestPointOnCircle(cx, cy, r, px, py));
		}
		double l = rSq / dSq;
		double h = r * Math.sqrt(Math.max(0.0, dSq - rSq)) / dSq;
		List<Point2D> result = new ArrayList<>(2);
		result.add(new Point2D(cx + dx * l - dy * h, cy + dy * l + dx * h));
		result.add(new Point2D(cx + dx * l + dy * h, cy + dy * l - dx * h));
		return result;
	}

	/**
	 * Reflects {@code (px, py)} across infinite line {@code a*x + b*y + c = 0}.
	 */
	public static Point2D reflectPointAcrossLine(
			double px, double py, double a, double b, double c) {
		Point2D foot = closestPointOnLine(a, b, c, px, py);
		if (foot == null) {
			return null;
		}
		return new Point2D(2.0 * foot.x - px, 2.0 * foot.y - py);
	}

	/**
	 * Reflects {@code (px, py)} across point {@code (mx, my)}.
	 */
	public static Point2D reflectPointAcrossPoint(
			double px, double py, double mx, double my) {
		return new Point2D(2.0 * mx - px, 2.0 * my - py);
	}
}
