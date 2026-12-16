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
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.geogebra.common.awt.GColor;
import org.geogebra.common.awt.GPoint;
import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.euclidian.EuclidianStyleBarStatic;
import org.geogebra.common.euclidian.Hits;
import org.geogebra.common.euclidian.draw.DrawPoint;
import org.geogebra.common.euclidian.event.PointerEventType;
import org.geogebra.common.kernel.ConstructionDefaults;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoLine;
import org.geogebra.common.kernel.geos.GeoPolygon;
import org.geogebra.common.kernel.geos.GeoRay;
import org.geogebra.common.kernel.geos.GeoSegment;
import org.geogebra.common.kernel.kernelND.GeoAxisND;
import org.geogebra.common.kernel.kernelND.GeoConicND;
import org.geogebra.common.kernel.kernelND.GeoPointND;
import org.geogebra.common.kernel.matrix.Coords;
import org.geogebra.desktop.euclidian.OlyGeoGeometrySnapD.Point2D;
import org.geogebra.desktop.gui.theme.OlyGeoFrameClockD;
import org.geogebra.desktop.gui.theme.OlyGeoThemeD;

/**
 * Renders olyGeo-style hover halos, smart snap crosshairs, floating hover hints,
 * subtle point-creation ripples, and extra tool previews on desktop 2D views.
 */
final class OlyGeoCanvasFeedbackD {

	private static final double FADE_RATE_HOVER = 14.0;
	private static final double FADE_RATE_HINT = 18.0;
	private static final double FADE_RATE_PREVIEW = 24.0;
	private static final double SNAP_SCALE_RATE = 20.0;
	private static final double HINT_POS_RATE = 26.0;
	private static final double RIPPLE_DURATION_SEC = 0.22;

	private static final Color FALLBACK_LINE_COLOR = new Color(0x1C, 0x1C, 0x1F);
	private static final Map<Integer, Integer> MODE_DEFAULT_GEO_MAP =
			EuclidianStyleBarStatic.createDefaultMap();

	private static final BasicStroke THIN_STROKE = new BasicStroke(1f);
	private static final BasicStroke RING_STROKE = new BasicStroke(1.5f);
	private static final BasicStroke INTERSECT_RING_STROKE = new BasicStroke(2.0f);
	private static final BasicStroke CURVE_RIBBON_STROKE =
			new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	private static final BasicStroke EXTRA_GUIDE_STROKE = new BasicStroke(
			1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[] { 3f, 4f }, 0f);

	private final EuclidianViewD view;
	private final OlyGeoFrameClockD.FrameListener frameListener = this::stepAnimation;
	private final List<Ripple> ripples = new ArrayList<>();
	private final Font hintFont;

	private boolean pointerInside;
	private int pointerX;
	private int pointerY;

	private SnapKind snapKind = SnapKind.NONE;
	private double snapXRW;
	private double snapYRW;
	private GeoPointND hoveredPoint;
	private GeoElement hoveredCurve;
	private GeoElement hoveredIntersectCurve1;
	private GeoElement hoveredIntersectCurve2;
	private String hintText;

	private double hoverAlpha;
	private double targetHoverAlpha;
	private double hintAlpha;
	private double targetHintAlpha;
	private double previewAlpha;
	private double targetPreviewAlpha;
	private double snapScale = 1.0;
	private double hintDisplayX;
	private double hintDisplayY;
	private double hintTargetX;
	private double hintTargetY;
	private boolean hintPosInitialized;
	private Object lastSnapIdentity;

	OlyGeoCanvasFeedbackD(EuclidianViewD view) {
		this.view = view;
		this.hintFont = new Font(OlyGeoThemeD.getPreferredUiFontFamily(), Font.PLAIN, 11);
	}

	void onPointerMoved(int x, int y) {
		this.pointerInside = true;
		this.pointerX = x;
		this.pointerY = y;
		updateSnapState(true);
		updatePreviewTarget();
		syncTimer();
		if (view.isShowing() && (hasPointSnap() || hoveredCurve != null || hasExtraPreview()
				|| hoverAlpha > 0.005 || hintAlpha > 0.005 || previewAlpha > 0.005)) {
			view.getJPanel().repaint();
		}
	}

	void clearHoverImmediate() {
		clearHoverTargets();
		hoverAlpha = 0.0;
		hintAlpha = 0.0;
		snapScale = 1.0;
		hintPosInitialized = false;
		lastSnapIdentity = null;
		view.setToolTipText(null);
		syncTimer();
		if (view.isShowing()) {
			view.getJPanel().repaint();
		}
	}

	void onPointerPressed(int x, int y) {
		this.pointerInside = true;
		this.pointerX = x;
		this.pointerY = y;
		EuclidianControllerD ec = getController();
		if (ec == null || ec.isOlyGeoDragging() || ec.getMode() == EuclidianConstants.MODE_DELETE) {
			clearHoverImmediate();
			view.setToolTipText(null);
		} else {
			updateSnapState(true);
		}
		updatePreviewTarget();
		syncTimer();
	}

	void onPointerDragged(int x, int y) {
		this.pointerInside = true;
		this.pointerX = x;
		this.pointerY = y;
		clearHoverImmediate();
		updatePreviewTarget();
		syncTimer();
	}

	void onPointerReleased(int x, int y, boolean allowRipple) {
		this.pointerInside = true;
		this.pointerX = x;
		this.pointerY = y;
		EuclidianControllerD ec = getController();
		if (allowRipple && ec != null && !ec.isOlyGeoDragging() && isPointCreatingMode(ec.getMode())) {
			double rx = hasPointSnap() ? snapXRW : view.toRealWorldCoordX(x);
			double ry = hasPointSnap() ? snapYRW : view.toRealWorldCoordY(y);
			if (Double.isFinite(rx) && Double.isFinite(ry)) {
				ripples.add(new Ripple(rx, ry, System.nanoTime(), resolveCreationRippleColor(ec.getMode())));
				if (ripples.size() > 6) {
					ripples.remove(0);
				}
			}
		}
		updateSnapState(true);
		updatePreviewTarget();
		syncTimer();
		if (view.isShowing()) {
			view.getJPanel().repaint();
		}
	}

	void onPointerExited() {
		this.pointerInside = false;
		EuclidianControllerD ec = getController();
		if (ec != null && ec.isOlyGeoDragging()) {
			clearHoverImmediate();
		} else {
			clearHoverTargets();
		}
		updatePreviewTarget();
		syncTimer();
	}

	void onModeChanged() {
		if (pointerInside) {
			updateSnapState(true);
		} else {
			clearHoverTargets();
		}
		updatePreviewTarget();
		syncTimer();
	}

	void onGeoRemoved(GeoElement geo) {
		if (geo == null) {
			return;
		}
		if (isHoverReferencing(geo) || snapKind == SnapKind.INTERSECTION) {
			clearHoverImmediate();
			view.setToolTipText(null);
		}
	}

	void onGeoUpdated(GeoElement geo) {
		if (geo == null || !isHoverReferencing(geo)) {
			return;
		}
		if (!isGeoAliveInView(geo)) {
			clearHoverImmediate();
			view.setToolTipText(null);
		}
	}

	void onGeoRenamed(GeoElement geo) {
		if (geo == null || !isHoverReferencing(geo)) {
			return;
		}
		if (pointerInside) {
			updateSnapState(true);
			syncTimer();
			if (view.isShowing()) {
				view.getJPanel().repaint();
			}
		} else {
			clearHoverImmediate();
		}
	}

	private boolean isHoverReferencing(GeoElement geo) {
		return (hoveredPoint != null && geo == hoveredPoint.toGeoElement())
				|| geo == hoveredCurve
				|| geo == hoveredIntersectCurve1
				|| geo == hoveredIntersectCurve2;
	}

	private boolean isGeoAliveInView(GeoElement geo) {
		return geo != null
				&& geo.isDefined()
				&& geo.isEuclidianVisible()
				&& view.getDrawableFor(geo) != null;
	}

	private boolean isHoveredTargetAlive() {
		switch (snapKind) {
			case EXISTING_POINT:
				return hoveredPoint != null && isGeoAliveInView(hoveredPoint.toGeoElement());
			case ATTACH_CURVE:
			case HOVER_CURVE:
				return isGeoAliveInView(hoveredCurve);
			case INTERSECTION:
				return isGeoAliveInView(hoveredIntersectCurve1)
						&& isGeoAliveInView(hoveredIntersectCurve2);
			default:
				return false;
		}
	}

	boolean hasPointSnap() {
		return pointerInside && (snapKind == SnapKind.EXISTING_POINT
				|| snapKind == SnapKind.INTERSECTION
				|| snapKind == SnapKind.ATTACH_CURVE);
	}

	double getSnapXRW() {
		return snapXRW;
	}

	double getSnapYRW() {
		return snapYRW;
	}

	boolean isShowingHint() {
		return pointerInside && hintText != null && targetHintAlpha > 0.5;
	}

	double getPreviewOpacity() {
		return Math.max(0.35, Math.min(1.0, previewAlpha));
	}

	Color resolveActivePreviewBaseColor() {
		EuclidianControllerD ec = getController();
		if (ec == null) {
			return null;
		}
		Integer defaultType = MODE_DEFAULT_GEO_MAP.get(ec.getMode());
		if (defaultType == null) {
			return null;
		}
		return resolveDefaultGeoColor(defaultType);
	}

	private Color resolveCreationRippleColor(int mode) {
		Integer defaultType = MODE_DEFAULT_GEO_MAP.get(mode);
		if (defaultType != null) {
			Color mapped = resolveDefaultGeoColor(defaultType);
			if (mapped != null) {
				return mapped;
			}
		}
		Color freePt = resolveDefaultGeoColor(ConstructionDefaults.DEFAULT_POINT_FREE);
		return freePt != null ? freePt : resolveLineFallbackColor();
	}

	private Color resolveLineFallbackColor() {
		Color lineColor = resolveDefaultGeoColor(ConstructionDefaults.DEFAULT_LINE);
		return lineColor != null ? lineColor : FALLBACK_LINE_COLOR;
	}

	private Color resolveDefaultGeoColor(int defaultType) {
		GeoElement def = view.getKernel().getConstruction().getConstructionDefaults()
				.getDefaultGeo(defaultType);
		return def != null ? toAwtRgb(def.getObjectColor(), null) : null;
	}

	private static Color toAwtRgb(GColor gc, Color fallback) {
		if (gc == null) {
			return fallback;
		}
		return new Color(gc.getRed(), gc.getGreen(), gc.getBlue());
	}

	private EuclidianControllerD getController() {
		return view.getEuclidianController() instanceof EuclidianControllerD ec ? ec : null;
	}

	private void clearHoverTargets() {
		snapKind = SnapKind.NONE;
		hoveredPoint = null;
		hoveredCurve = null;
		hoveredIntersectCurve1 = null;
		hoveredIntersectCurve2 = null;
		hintText = null;
		targetHoverAlpha = 0.0;
		targetHintAlpha = 0.0;
		lastSnapIdentity = null;
		if (hintAlpha <= 0.02) {
			hintPosInitialized = false;
			snapScale = 1.0;
		}
	}

	private void clearStaleHoverOnPaint() {
		clearHoverTargets();
		hoverAlpha = 0.0;
		hintAlpha = 0.0;
		snapScale = 1.0;
		hintPosInitialized = false;
		lastSnapIdentity = null;
	}

	private void triggerSnapPopIfChanged(Object identity) {
		if (!Objects.equals(identity, lastSnapIdentity)) {
			lastSnapIdentity = identity;
			snapScale = 0.78;
		}
	}

	private void updatePreviewTarget() {
		boolean active = view.getPreviewDrawable() != null || hasExtraPreview();
		targetPreviewAlpha = active ? 1.0 : 0.0;
		if (active && previewAlpha > 0.35) {
			// Keep preview instantaneous once active so it tracks pointer 1:1.
			previewAlpha = 1.0;
		}
	}

	private boolean needsAnimation() {
		return Math.abs(targetHoverAlpha - hoverAlpha) > 0.005
				|| Math.abs(targetHintAlpha - hintAlpha) > 0.005
				|| Math.abs(targetPreviewAlpha - previewAlpha) > 0.005
				|| Math.abs(1.0 - snapScale) > 0.005
				|| (hintPosInitialized && (Math.abs(hintTargetX - hintDisplayX) > 0.25
						|| Math.abs(hintTargetY - hintDisplayY) > 0.25))
				|| !ripples.isEmpty();
	}

	private void syncTimer() {
		if (needsAnimation()) {
			OlyGeoFrameClockD.getInstance().register(frameListener);
		} else {
			OlyGeoFrameClockD.getInstance().unregister(frameListener);
		}
	}

	private boolean stepAnimation(long nowNanos, double dtSec) {
		hoverAlpha = OlyGeoFrameClockD.expApproach(
				hoverAlpha, targetHoverAlpha, FADE_RATE_HOVER, dtSec, 0.005);
		hintAlpha = OlyGeoFrameClockD.expApproach(
				hintAlpha, targetHintAlpha, FADE_RATE_HINT, dtSec, 0.005);
		previewAlpha = OlyGeoFrameClockD.expApproach(
				previewAlpha, targetPreviewAlpha, FADE_RATE_PREVIEW, dtSec, 0.005);
		snapScale = OlyGeoFrameClockD.expApproach(snapScale, 1.0, SNAP_SCALE_RATE, dtSec, 0.005);
		if (hintPosInitialized) {
			hintDisplayX = OlyGeoFrameClockD.expApproach(
					hintDisplayX, hintTargetX, HINT_POS_RATE, dtSec, 0.25);
			hintDisplayY = OlyGeoFrameClockD.expApproach(
					hintDisplayY, hintTargetY, HINT_POS_RATE, dtSec, 0.25);
		}
		if (targetHoverAlpha == 0.0 && hoverAlpha <= 0.005
				&& targetHintAlpha == 0.0 && hintAlpha <= 0.005) {
			hintPosInitialized = false;
			lastSnapIdentity = null;
			snapScale = 1.0;
		}

		Iterator<Ripple> it = ripples.iterator();
		while (it.hasNext()) {
			Ripple r = it.next();
			if ((nowNanos - r.startNanos) / 1_000_000_000.0 >= RIPPLE_DURATION_SEC) {
				it.remove();
			}
		}

		boolean keep = needsAnimation();
		if (view.isShowing()) {
			view.getJPanel().repaint();
		}
		return keep;
	}

	private void updateSnapState(boolean refreshHits) {
		EuclidianControllerD ec = getController();
		if (ec == null || ec.isOlyGeoDragging() || !pointerInside) {
			clearHoverTargets();
			return;
		}

		if (refreshHits) {
			view.setHits(new GPoint(pointerX, pointerY), PointerEventType.MOUSE);
		}
		Hits hits = view.getHits();
		if (hits == null || hits.isEmpty()) {
			clearHoverTargets();
			return;
		}

		int mode = ec.getMode();
		int cap = Math.max(1, view.getApplication().getCapturingThreshold(PointerEventType.MOUSE));

		GeoPointND bestPt = null;
		double bestPtDist = Double.POSITIVE_INFINITY;
		double bestPtXRW = 0;
		double bestPtYRW = 0;

		List<GeoElement> nearCurves = new ArrayList<>(8);
		GeoPolygon fallbackPoly = null;

		for (GeoElement geo : hits) {
			if (!isGeoAliveInView(geo) || geo instanceof GeoAxisND) {
				continue;
			}
			if (mode == EuclidianConstants.MODE_MOVE && !geo.isSelectionAllowed(view)) {
				continue;
			}
			if (geo instanceof GeoPointND pt) {
				Coords c = view.getCoordsForView(pt.getInhomCoordsInD3());
				double wx = c.getX();
				double wy = c.getY();
				if (!Double.isFinite(wx) || !Double.isFinite(wy)) {
					continue;
				}
				double dist = Math.hypot(
						view.toScreenCoordXd(wx) - pointerX,
						view.toScreenCoordYd(wy) - pointerY);
				if (dist < bestPtDist) {
					bestPtDist = dist;
					bestPt = pt;
					bestPtXRW = wx;
					bestPtYRW = wy;
				}
			} else if (isIntersectableCurve(geo) && nearCurves.size() < 10) {
				nearCurves.add(geo);
			} else if (geo instanceof GeoPolygon poly && fallbackPoly == null) {
				fallbackPoly = poly;
			}
		}

		if (bestPt != null) {
			triggerSnapPopIfChanged(bestPt);
			snapKind = SnapKind.EXISTING_POINT;
			hoveredPoint = bestPt;
			hoveredCurve = null;
			hoveredIntersectCurve1 = null;
			hoveredIntersectCurve2 = null;
			snapXRW = bestPtXRW;
			snapYRW = bestPtYRW;
			targetHoverAlpha = 1.0;
			setHint(buildPointHint(bestPt, mode));
			return;
		}

		if (nearCurves.size() >= 2 && (mode == EuclidianConstants.MODE_INTERSECT
				|| mode == EuclidianConstants.MODE_MOVE || isPointCreatingMode(mode))) {
			IntersectionMatch ixMatch = findClosestIntersection(
					nearCurves, Math.max(12.0, cap * 3.5));
			if (ixMatch != null) {
				triggerSnapPopIfChanged(
						"IX:" + Math.round(ixMatch.point.x * 1e4) + ":" + Math.round(ixMatch.point.y * 1e4));
				snapKind = SnapKind.INTERSECTION;
				hoveredPoint = null;
				hoveredCurve = null;
				hoveredIntersectCurve1 = ixMatch.curve1;
				hoveredIntersectCurve2 = ixMatch.curve2;
				snapXRW = ixMatch.point.x;
				snapYRW = ixMatch.point.y;
				targetHoverAlpha = 1.0;
				setHint(isVietnamese() ? "Nhấn để tạo giao điểm" : "Click to create intersection");
				return;
			}
		}

		if (!nearCurves.isEmpty()) {
			GeoElement topCurve = nearCurves.get(0);
			hoveredPoint = null;
			hoveredCurve = topCurve;
			hoveredIntersectCurve1 = null;
			hoveredIntersectCurve2 = null;
			boolean specialCurveTool = isCurveActionHover(mode, topCurve, ec);
			if (!specialCurveTool && isPointCreatingMode(mode)) {
				Point2D projected = projectOntoCurve(topCurve,
						view.toRealWorldCoordX(pointerX), view.toRealWorldCoordY(pointerY));
				if (projected != null) {
					double screenDist = Math.hypot(
							view.toScreenCoordXd(projected.x) - pointerX,
							view.toScreenCoordYd(projected.y) - pointerY);
					double attachTol = cap + Math.max(4.0, topCurve.getLineThickness() / 2.0 + 2.0);
					if (screenDist <= attachTol) {
						triggerSnapPopIfChanged(topCurve);
						snapKind = SnapKind.ATTACH_CURVE;
						snapXRW = projected.x;
						snapYRW = projected.y;
						targetHoverAlpha = 1.0;
						setHint(buildAttachHint(topCurve));
						return;
					}
				}
			}

			triggerSnapPopIfChanged(topCurve);
			snapKind = SnapKind.HOVER_CURVE;
			targetHoverAlpha = 1.0;
			setHint(buildCurveHint(topCurve, mode, ec));
			return;
		}

		if (fallbackPoly != null) {
			triggerSnapPopIfChanged(fallbackPoly);
			snapKind = SnapKind.HOVER_CURVE;
			hoveredPoint = null;
			hoveredCurve = fallbackPoly;
			hoveredIntersectCurve1 = null;
			hoveredIntersectCurve2 = null;
			targetHoverAlpha = 1.0;
			setHint(formatLabel(fallbackPoly) + " · " + fallbackPoly.translatedTypeString());
			return;
		}

		clearHoverTargets();
	}

	private boolean isCurveActionHover(int mode, GeoElement curve, EuclidianControllerD ec) {
		if (mode == EuclidianConstants.MODE_MIDPOINT && ec.getOlyGeoSelectedPoints().isEmpty()
				&& (curve instanceof GeoSegment || isCircle(curve))) {
			return true;
		}
		if (mode == EuclidianConstants.MODE_LINE_BISECTOR
				&& ec.getOlyGeoSelectedPoints().isEmpty() && curve instanceof GeoSegment) {
			return true;
		}
		if ((mode == EuclidianConstants.MODE_ORTHOGONAL || mode == EuclidianConstants.MODE_PARALLEL)
				&& ec.getOlyGeoSelectedLines().isEmpty() && curve instanceof GeoLine) {
			return true;
		}
		if (mode == EuclidianConstants.MODE_TANGENTS && isCircle(curve)
				&& ec.getOlyGeoSelectedConics().isEmpty()) {
			return true;
		}
		return mode == EuclidianConstants.MODE_MIRROR_AT_LINE
				&& curve instanceof GeoLine && ec.getOlyGeoSelectedLines().isEmpty();
	}

	private static boolean isIntersectableCurve(GeoElement geo) {
		return geo instanceof GeoLine || isCircle(geo);
	}

	private static boolean isCircle(GeoElement geo) {
		return geo instanceof GeoConicND conic && conic.isCircle();
	}

	private IntersectionMatch findClosestIntersection(List<GeoElement> curves, double maxDistPx) {
		IntersectionMatch best = null;
		double bestDist = maxDistPx;
		int count = Math.min(curves.size(), 8);
		for (int i = 0; i < count; i++) {
			GeoElement c1 = curves.get(i);
			for (int j = i + 1; j < count; j++) {
				GeoElement c2 = curves.get(j);
				List<Point2D> candidates = computePairIntersections(c1, c2);
				for (Point2D pt : candidates) {
					double sx = view.toScreenCoordXd(pt.x);
					double sy = view.toScreenCoordYd(pt.y);
					double d = Math.hypot(sx - pointerX, sy - pointerY);
					if (d <= bestDist) {
						bestDist = d;
						best = new IntersectionMatch(pt, c1, c2);
					}
				}
			}
		}
		return best;
	}

	private List<Point2D> computePairIntersections(GeoElement g1, GeoElement g2) {
		if (g1 instanceof GeoLine l1 && g2 instanceof GeoLine l2) {
			Point2D p = OlyGeoGeometrySnapD.intersectLines(
					l1.getX(), l1.getY(), l1.getZ(), l2.getX(), l2.getY(), l2.getZ());
			if (p != null && OlyGeoGeometrySnapD.isPointOnSegmentOrRay(l1, p.x, p.y)
					&& OlyGeoGeometrySnapD.isPointOnSegmentOrRay(l2, p.x, p.y)) {
				return Collections.singletonList(p);
			}
			return Collections.emptyList();
		}
		if (g1 instanceof GeoLine line && g2 instanceof GeoConicND conic && conic.isCircle()) {
			return intersectLineWithCircle(line, conic);
		}
		if (g2 instanceof GeoLine line && g1 instanceof GeoConicND conic && conic.isCircle()) {
			return intersectLineWithCircle(line, conic);
		}
		if (g1 instanceof GeoConicND c1 && g2 instanceof GeoConicND c2
				&& c1.isCircle() && c2.isCircle()) {
			Coords center1 = getCircleCenter(c1);
			Coords center2 = getCircleCenter(c2);
			double r1 = getCircleRadius(c1);
			double r2 = getCircleRadius(c2);
			if (r1 <= 0 || r2 <= 0) {
				return Collections.emptyList();
			}
			return OlyGeoGeometrySnapD.intersectCircles(
					center1.getX(), center1.getY(), r1, center2.getX(), center2.getY(), r2);
		}
		return Collections.emptyList();
	}

	private List<Point2D> intersectLineWithCircle(GeoLine line, GeoConicND conic) {
		Coords center = getCircleCenter(conic);
		double r = getCircleRadius(conic);
		if (r <= 0) {
			return Collections.emptyList();
		}
		List<Point2D> pts = OlyGeoGeometrySnapD.intersectLineCircle(
				line.getX(), line.getY(), line.getZ(), center.getX(), center.getY(), r);
		if (pts.isEmpty()) {
			return pts;
		}
		List<Point2D> filtered = new ArrayList<>(pts.size());
		for (Point2D p : pts) {
			if (OlyGeoGeometrySnapD.isPointOnSegmentOrRay(line, p.x, p.y)) {
				filtered.add(p);
			}
		}
		return filtered;
	}

	private Point2D projectOntoCurve(GeoElement geo, double wx, double wy) {
		if (geo instanceof GeoSegment seg) {
			Coords a = seg.getStartInhomCoords();
			Coords b = seg.getEndInhomCoords();
			return OlyGeoGeometrySnapD.closestPointOnSegment(a.getX(), a.getY(), b.getX(), b.getY(), wx, wy);
		}
		if (geo instanceof GeoRay ray) {
			Coords start = ray.getStartInhomCoords();
			double[] dir = new double[3];
			ray.getDirection(dir);
			return OlyGeoGeometrySnapD.closestPointOnRay(
					start.getX(), start.getY(), dir[0], dir[1], wx, wy);
		}
		if (geo instanceof GeoLine line) {
			return OlyGeoGeometrySnapD.closestPointOnLine(
					line.getX(), line.getY(), line.getZ(), wx, wy);
		}
		if (geo instanceof GeoConicND conic && conic.isCircle()) {
			Coords center = getCircleCenter(conic);
			double r = getCircleRadius(conic);
			if (r > 0) {
				return OlyGeoGeometrySnapD.closestPointOnCircle(center.getX(), center.getY(), r, wx, wy);
			}
		}
		return null;
	}

	private Coords getCircleCenter(GeoConicND conic) {
		return view.getCoordsForView(conic.getMidpointND());
	}

	private static double getCircleRadius(GeoConicND conic) {
		double[] axes = conic.getHalfAxes();
		if (axes == null || axes.length == 0 || !Double.isFinite(axes[0])) {
			return -1.0;
		}
		return axes[0];
	}

	private void setHint(String text) {
		this.hintText = text;
		this.targetHintAlpha = text != null ? 1.0 : 0.0;
		if (text != null) {
			view.setToolTipText(null);
		}
	}

	private boolean isVietnamese() {
		return "vi".equals(view.getApplication().getLocalization().getLocale().getLanguage());
	}

	private String buildPointHint(GeoPointND pt, int mode) {
		String label = formatLabel(pt.toGeoElement());
		if (mode == EuclidianConstants.MODE_MOVE) {
			return isVietnamese() ? label + " · Kéo để di chuyển" : label + " · Drag to move";
		}
		return isVietnamese() ? label + " · Nhấn để chọn điểm" : label + " · Click to use point";
	}

	private String buildAttachHint(GeoElement curve) {
		String label = formatLabel(curve);
		return isVietnamese() ? "Nhấn để gắn điểm lên " + label : "Click to attach a point to " + label;
	}

	private String buildCurveHint(GeoElement curve, int mode, EuclidianControllerD ec) {
		String label = formatLabel(curve);
		if (mode == EuclidianConstants.MODE_MIDPOINT && (curve instanceof GeoSegment || isCircle(curve))) {
			return isVietnamese()
					? "Nhấn để lấy trung điểm / tâm"
					: "Click for midpoint / center";
		}
		if (mode == EuclidianConstants.MODE_LINE_BISECTOR
				&& ec.getOlyGeoSelectedPoints().isEmpty() && curve instanceof GeoSegment) {
			return isVietnamese()
					? "Nhấn để dựng đường trung trực"
					: "Click for perpendicular bisector";
		}
		if (mode == EuclidianConstants.MODE_ORTHOGONAL || mode == EuclidianConstants.MODE_PARALLEL) {
			return isVietnamese() ? label + " · Nhấn để chọn đường thẳng" : label + " · Click to use line";
		}
		return label + " · " + curve.translatedTypeString();
	}

	private static String formatLabel(GeoElement geo) {
		String simple = geo.getLabelSimple();
		if (simple != null && !simple.isEmpty()) {
			return simple;
		}
		String def = geo.getLabel(StringTemplate.defaultTemplate);
		return def != null ? def : "";
	}

	void paintUnderPreview(Graphics2D rawG2) {
		Graphics2D g2 = (Graphics2D) rawG2.create();
		try {
			enableQualityHints(g2);
			paintParentCurveHover(g2);
			paintSelectedParentPointHalos(g2);
			paintCreationRipples(g2);
		} finally {
			g2.dispose();
		}
	}

	void paintExtraPreviews(Graphics2D rawG2) {
		EuclidianControllerD ec = getController();
		if (!pointerInside || ec == null || ec.isOlyGeoDragging()) {
			return;
		}
		Graphics2D g2 = (Graphics2D) rawG2.create();
		try {
			enableQualityHints(g2);
			paintExtraModePreview(g2, ec);
		} finally {
			g2.dispose();
		}
	}

	void paintOverPreview(Graphics2D rawG2) {
		Graphics2D g2 = (Graphics2D) rawG2.create();
		try {
			enableQualityHints(g2);
			paintSnapPrimitive(g2);
			paintFloatingHint(g2);
		} finally {
			g2.dispose();
		}
	}

	private static void enableQualityHints(Graphics2D g2) {
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
	}

	private void paintParentCurveHover(Graphics2D g2) {
		EuclidianControllerD ec = getController();
		if (ec != null && ec.isOlyGeoDragging()) {
			return;
		}
		if (hoverAlpha <= 0.02 || hoveredCurve == null) {
			return;
		}
		if (!isHoveredTargetAlive()) {
			clearStaleHoverOnPaint();
			return;
		}
		int alpha = clampAlpha(Math.round(34.0 * hoverAlpha));
		if (alpha <= 0) {
			return;
		}
		g2.setStroke(CURVE_RIBBON_STROKE);
		if (hoveredCurve instanceof GeoPolygon poly) {
			g2.setColor(new Color(0x55, 0x55, 0x55, alpha));
			int len = poly.getPointsLength();
			if (len >= 3) {
				Path2D.Double path = new Path2D.Double();
				for (int i = 0; i < len; i++) {
					double sx = view.toScreenCoordXd(poly.getPointX(i));
					double sy = view.toScreenCoordYd(poly.getPointY(i));
					if (i == 0) {
						path.moveTo(sx, sy);
					} else {
						path.lineTo(sx, sy);
					}
				}
				path.closePath();
				g2.draw(path);
			}
			return;
		}

		g2.setColor(new Color(0x44, 0x44, 0x44, alpha));
		if (hoveredCurve instanceof GeoSegment seg) {
			Coords a = seg.getStartInhomCoords();
			Coords b = seg.getEndInhomCoords();
			g2.draw(new Line2D.Double(
					view.toScreenCoordXd(a.getX()), view.toScreenCoordYd(a.getY()),
					view.toScreenCoordXd(b.getX()), view.toScreenCoordYd(b.getY())));
		} else if (hoveredCurve instanceof GeoRay ray) {
			paintRayRibbon(g2, ray);
		} else if (hoveredCurve instanceof GeoLine line) {
			paintInfiniteLineWithCurrentStyle(g2, line.getX(), line.getY(), line.getZ());
		} else if (hoveredCurve instanceof GeoConicND conic && conic.isCircle()) {
			Coords center = getCircleCenter(conic);
			double r = getCircleRadius(conic);
			if (r > 0) {
				double cx = view.toScreenCoordXd(center.getX());
				double cy = view.toScreenCoordYd(center.getY());
				double rx = r * view.getXscale();
				double ry = r * view.getYscale();
				g2.draw(new Ellipse2D.Double(cx - rx, cy - ry, 2.0 * rx, 2.0 * ry));
			}
		}
	}

	private void paintRayRibbon(Graphics2D g2, GeoRay ray) {
		Coords start = ray.getStartInhomCoords();
		double[] dir = new double[3];
		ray.getDirection(dir);
		double[] clipped = clipWorldLineToScreen(ray.getX(), ray.getY(), ray.getZ());
		if (clipped == null) {
			return;
		}
		double p1x = clipped[0];
		double p1y = clipped[1];
		double p2x = clipped[2];
		double p2y = clipped[3];
		double d1 = (p1x - start.getX()) * dir[0] + (p1y - start.getY()) * dir[1];
		double d2 = (p2x - start.getX()) * dir[0] + (p2y - start.getY()) * dir[1];
		double endX = d1 >= d2 ? p1x : p2x;
		double endY = d1 >= d2 ? p1y : p2y;
		if (Math.max(d1, d2) >= -1e-6) {
			g2.draw(new Line2D.Double(
					view.toScreenCoordXd(start.getX()), view.toScreenCoordYd(start.getY()),
					view.toScreenCoordXd(endX), view.toScreenCoordYd(endY)));
		}
	}

	private void paintSelectedParentPointHalos(Graphics2D g2) {
		EuclidianControllerD ec = getController();
		if (ec == null) {
			return;
		}
		List<GeoPointND> selected = ec.getOlyGeoSelectedPoints();
		if (selected.isEmpty()) {
			return;
		}
		Color fallback = resolveLineFallbackColor();
		for (GeoPointND pt : selected) {
			Coords c = view.getCoordsForView(pt.getInhomCoordsInD3());
			double sx = view.toScreenCoordXd(c.getX());
			double sy = view.toScreenCoordYd(c.getY());
			if (!Double.isFinite(sx) || !Double.isFinite(sy)) {
				continue;
			}
			Color ptColor = toAwtRgb(pt.toGeoElement().getObjectColor(), fallback);
			Ellipse2D.Double halo = new Ellipse2D.Double(sx - 11.0, sy - 11.0, 22.0, 22.0);
			g2.setColor(new Color(ptColor.getRed(), ptColor.getGreen(), ptColor.getBlue(), 28));
			g2.fill(halo);
			g2.setColor(new Color(ptColor.getRed(), ptColor.getGreen(), ptColor.getBlue(), 115));
			g2.setStroke(THIN_STROKE);
			g2.draw(halo);
		}
	}

	private void paintCreationRipples(Graphics2D g2) {
		if (ripples.isEmpty()) {
			return;
		}
		long now = System.nanoTime();
		g2.setStroke(RING_STROKE);
		for (Ripple r : ripples) {
			double t = Math.max(0.0, Math.min(1.0,
					(now - r.startNanos) / 1_000_000_000.0 / RIPPLE_DURATION_SEC));
			double easeOut = 1.0 - Math.pow(1.0 - t, 3.0);
			int alpha = clampAlpha(Math.round(80.0 * (1.0 - t)));
			if (alpha <= 0) {
				continue;
			}
			double sx = view.toScreenCoordXd(r.xRW);
			double sy = view.toScreenCoordYd(r.yRW);
			double radius = 5.0 + 11.0 * easeOut;
			g2.setColor(new Color(
					r.color.getRed(), r.color.getGreen(), r.color.getBlue(), alpha));
			g2.draw(new Ellipse2D.Double(sx - radius, sy - radius, 2.0 * radius, 2.0 * radius));
		}
	}

	private boolean hasExtraPreview() {
		EuclidianControllerD ec = getController();
		if (!pointerInside || ec == null || ec.isOlyGeoDragging()) {
			return false;
		}
		int mode = ec.getMode();
		return mode == EuclidianConstants.MODE_MIDPOINT
				|| mode == EuclidianConstants.MODE_LINE_BISECTOR
				|| mode == EuclidianConstants.MODE_ORTHOGONAL
				|| mode == EuclidianConstants.MODE_PARALLEL
				|| mode == EuclidianConstants.MODE_TANGENTS
				|| mode == EuclidianConstants.MODE_MIRROR_AT_LINE
				|| mode == EuclidianConstants.MODE_MIRROR_AT_POINT;
	}

	private void paintExtraModePreview(Graphics2D g2, EuclidianControllerD ec) {
		int mode = ec.getMode();
		if (mode == EuclidianConstants.MODE_MIDPOINT) {
			paintMidpointPreview(g2, ec);
		} else if (mode == EuclidianConstants.MODE_LINE_BISECTOR) {
			paintPerpBisectorSegmentPreview(g2, ec);
		} else if (mode == EuclidianConstants.MODE_ORTHOGONAL) {
			paintOrthogonalPointFirstPreview(g2, ec);
		} else if (mode == EuclidianConstants.MODE_PARALLEL) {
			paintParallelPointFirstPreview(g2, ec);
		} else if (mode == EuclidianConstants.MODE_TANGENTS) {
			paintTangentsPreview(g2, ec);
		} else if (mode == EuclidianConstants.MODE_MIRROR_AT_LINE) {
			paintMirrorAtLinePreview(g2, ec);
		} else if (mode == EuclidianConstants.MODE_MIRROR_AT_POINT) {
			paintMirrorAtPointPreview(g2, ec);
		}
	}

	private Color previewColor(Color base, int baseAlpha) {
		Color rgb = base != null ? base : resolveLineFallbackColor();
		double scale = getPreviewOpacity();
		return new Color(rgb.getRed(), rgb.getGreen(), rgb.getBlue(),
				clampAlpha(Math.round(baseAlpha * scale)));
	}

	private void paintMidpointPreview(Graphics2D g2, EuclidianControllerD ec) {
		Color ptColor = resolveDefaultGeoColor(ConstructionDefaults.DEFAULT_POINT_DEPENDENT);
		if (ptColor == null) {
			ptColor = resolveLineFallbackColor();
		}
		List<GeoPointND> pts = ec.getOlyGeoSelectedPoints();
		if (pts.size() == 1) {
			Coords p1 = view.getCoordsForView(pts.get(0).getInhomCoordsInD3());
			Point2D p2 = currentTargetWorldPoint();
			g2.setColor(previewColor(resolveLineFallbackColor(), 95));
			g2.setStroke(EXTRA_GUIDE_STROKE);
			g2.draw(new Line2D.Double(
					view.toScreenCoordXd(p1.getX()), view.toScreenCoordYd(p1.getY()),
					view.toScreenCoordXd(p2.x), view.toScreenCoordYd(p2.y)));
			paintPreviewPointMarker(
					g2, 0.5 * (p1.getX() + p2.x), 0.5 * (p1.getY() + p2.y), false, ptColor);
			return;
		}
		if (pts.isEmpty() && hoveredCurve instanceof GeoSegment seg) {
			Coords a = seg.getStartInhomCoords();
			Coords b = seg.getEndInhomCoords();
			paintPreviewPointMarker(
					g2, 0.5 * (a.getX() + b.getX()), 0.5 * (a.getY() + b.getY()), false, ptColor);
		} else if (pts.isEmpty() && isCircle(hoveredCurve)) {
			Coords center = getCircleCenter((GeoConicND) hoveredCurve);
			paintPreviewPointMarker(g2, center.getX(), center.getY(), true, ptColor);
		}
	}

	private void paintPerpBisectorSegmentPreview(Graphics2D g2, EuclidianControllerD ec) {
		if (!ec.getOlyGeoSelectedPoints().isEmpty() || !(hoveredCurve instanceof GeoSegment seg)) {
			return;
		}
		Coords a = seg.getStartInhomCoords();
		Coords b = seg.getEndInhomCoords();
		double dx = b.getX() - a.getX();
		double dy = b.getY() - a.getY();
		double mx = 0.5 * (a.getX() + b.getX());
		double my = 0.5 * (a.getY() + b.getY());
		double c = -(dx * mx + dy * my);
		Color lineColor = resolveLineFallbackColor();
		g2.setColor(previewColor(lineColor, 170));
		g2.setStroke(OlyGeoPreviewGraphics2DD.PREVIEW_STROKE);
		paintInfiniteLineWithCurrentStyle(g2, dx, dy, c);
	}

	private void paintOrthogonalPointFirstPreview(Graphics2D g2, EuclidianControllerD ec) {
		List<GeoPointND> pts = ec.getOlyGeoSelectedPoints();
		if (pts.size() != 1 || !ec.getOlyGeoSelectedLines().isEmpty()
				|| !(hoveredCurve instanceof GeoLine line)) {
			return;
		}
		Coords p1 = view.getCoordsForView(pts.get(0).getInhomCoordsInD3());
		// Given line a*x + b*y + c = 0 -> perpendicular normal is (-b, a), line is -b*x + a*y + c2 = 0
		double pa = -line.getY();
		double pb = line.getX();
		double pc = -(pa * p1.getX() + pb * p1.getY());
		Color lineColor = resolveLineFallbackColor();
		g2.setColor(previewColor(lineColor, 170));
		g2.setStroke(OlyGeoPreviewGraphics2DD.PREVIEW_STROKE);
		paintInfiniteLineWithCurrentStyle(g2, pa, pb, pc);

		Point2D foot = OlyGeoGeometrySnapD.closestPointOnLine(
				line.getX(), line.getY(), line.getZ(), p1.getX(), p1.getY());
		if (foot != null) {
			paintSmallRing(g2, foot.x, foot.y, lineColor);
		}
	}

	private void paintParallelPointFirstPreview(Graphics2D g2, EuclidianControllerD ec) {
		List<GeoPointND> pts = ec.getOlyGeoSelectedPoints();
		if (pts.size() != 1 || !ec.getOlyGeoSelectedLines().isEmpty()
				|| !(hoveredCurve instanceof GeoLine line)) {
			return;
		}
		Coords p1 = view.getCoordsForView(pts.get(0).getInhomCoordsInD3());
		double a = line.getX();
		double b = line.getY();
		double pc = -(a * p1.getX() + b * p1.getY());
		Color lineColor = resolveLineFallbackColor();
		g2.setColor(previewColor(lineColor, 170));
		g2.setStroke(OlyGeoPreviewGraphics2DD.PREVIEW_STROKE);
		paintInfiniteLineWithCurrentStyle(g2, a, b, pc);
	}

	private void paintTangentsPreview(Graphics2D g2, EuclidianControllerD ec) {
		Coords pointCoord = null;
		GeoConicND conic = null;
		List<GeoPointND> pts = ec.getOlyGeoSelectedPoints();
		List<GeoConicND> conics = ec.getOlyGeoSelectedConics();
		if (pts.size() == 1 && isCircle(hoveredCurve)) {
			pointCoord = view.getCoordsForView(pts.get(0).getInhomCoordsInD3());
			conic = (GeoConicND) hoveredCurve;
		} else if (conics.size() == 1 && conics.get(0).isCircle()) {
			Point2D p = currentTargetWorldPoint();
			pointCoord = new Coords(p.x, p.y, 1.0);
			conic = conics.get(0);
		}
		if (pointCoord == null || conic == null) {
			return;
		}
		Coords center = getCircleCenter(conic);
		double r = getCircleRadius(conic);
		List<Point2D> touchPts = OlyGeoGeometrySnapD.computeCircleTangents(
				pointCoord.getX(), pointCoord.getY(), center.getX(), center.getY(), r);
		if (touchPts.isEmpty()) {
			return;
		}
		Color lineColor = resolveLineFallbackColor();
		g2.setColor(previewColor(lineColor, 170));
		g2.setStroke(OlyGeoPreviewGraphics2DD.PREVIEW_STROKE);
		for (Point2D tp : touchPts) {
			// Tangent line at tp on circle: (tp.x - cx)*x + (tp.y - cy)*y - ... = 0
			double la = tp.x - center.getX();
			double lb = tp.y - center.getY();
			double lc = -(la * tp.x + lb * tp.y);
			paintInfiniteLineWithCurrentStyle(g2, la, lb, lc);
			paintSmallRing(g2, tp.x, tp.y, lineColor);
		}
	}

	private void paintMirrorAtLinePreview(Graphics2D g2, EuclidianControllerD ec) {
		if (!(hoveredCurve instanceof GeoLine mirror)) {
			return;
		}
		GeoElement source = pickFirstSelectedMirrorSource(ec);
		if (source == null || source == mirror) {
			return;
		}
		double ma = mirror.getX();
		double mb = mirror.getY();
		double mc = mirror.getZ();
		paintReflectedGeometry(g2, source, p -> OlyGeoGeometrySnapD.reflectPointAcrossLine(p.x, p.y, ma, mb, mc));
	}

	private void paintMirrorAtPointPreview(Graphics2D g2, EuclidianControllerD ec) {
		if (hoveredPoint == null) {
			return;
		}
		GeoElement source = pickFirstSelectedMirrorSource(ec);
		if (source == null || source == hoveredPoint.toGeoElement()) {
			return;
		}
		Coords mc = view.getCoordsForView(hoveredPoint.getInhomCoordsInD3());
		double mx = mc.getX();
		double my = mc.getY();
		paintReflectedGeometry(g2, source, p -> OlyGeoGeometrySnapD.reflectPointAcrossPoint(p.x, p.y, mx, my));
	}

	@FunctionalInterface
	private interface PointTransform {
		Point2D apply(Point2D p);
	}

	private void paintReflectedGeometry(Graphics2D g2, GeoElement source, PointTransform tx) {
		Color srcColor = toAwtRgb(source.getObjectColor(), resolveLineFallbackColor());
		g2.setColor(previewColor(srcColor, 170));
		g2.setStroke(OlyGeoPreviewGraphics2DD.PREVIEW_STROKE);
		if (source instanceof GeoPointND pt) {
			Coords c = view.getCoordsForView(pt.getInhomCoordsInD3());
			Point2D rp = tx.apply(new Point2D(c.getX(), c.getY()));
			if (rp != null) {
				g2.setColor(previewColor(srcColor, 90));
				g2.setStroke(EXTRA_GUIDE_STROKE);
				g2.draw(new Line2D.Double(
						view.toScreenCoordXd(c.getX()), view.toScreenCoordYd(c.getY()),
						view.toScreenCoordXd(rp.x), view.toScreenCoordYd(rp.y)));
				paintPreviewPointMarker(g2, rp.x, rp.y, false, srcColor);
			}
		} else if (source instanceof GeoSegment seg) {
			Coords a = seg.getStartInhomCoords();
			Coords b = seg.getEndInhomCoords();
			Point2D ra = tx.apply(new Point2D(a.getX(), a.getY()));
			Point2D rb = tx.apply(new Point2D(b.getX(), b.getY()));
			if (ra != null && rb != null) {
				g2.draw(new Line2D.Double(
						view.toScreenCoordXd(ra.x), view.toScreenCoordYd(ra.y),
						view.toScreenCoordXd(rb.x), view.toScreenCoordYd(rb.y)));
			}
		} else if (source instanceof GeoLine line) {
			Coords s = line.getStartInhomCoords();
			Point2D p1 = new Point2D(s.getX(), s.getY());
			Point2D p2 = new Point2D(s.getX() + line.getY(), s.getY() - line.getX());
			Point2D rp1 = tx.apply(p1);
			Point2D rp2 = tx.apply(p2);
			if (rp1 != null && rp2 != null) {
				double la = rp1.y - rp2.y;
				double lb = rp2.x - rp1.x;
				double lc = -(la * rp1.x + lb * rp1.y);
				paintInfiniteLineWithCurrentStyle(g2, la, lb, lc);
			}
		} else if (source instanceof GeoConicND conic && conic.isCircle()) {
			Coords center = getCircleCenter(conic);
			double r = getCircleRadius(conic);
			Point2D rc = tx.apply(new Point2D(center.getX(), center.getY()));
			if (rc != null && r > 0) {
				double sx = view.toScreenCoordXd(rc.x);
				double sy = view.toScreenCoordYd(rc.y);
				double rx = r * view.getXscale();
				double ry = r * view.getYscale();
				g2.draw(new Ellipse2D.Double(sx - rx, sy - ry, 2.0 * rx, 2.0 * ry));
			}
		}
	}

	private static GeoElement pickFirstSelectedMirrorSource(EuclidianControllerD ec) {
		if (!ec.getOlyGeoSelectedPoints().isEmpty()) {
			return ec.getOlyGeoSelectedPoints().get(0).toGeoElement();
		}
		if (!ec.getOlyGeoSelectedSegments().isEmpty()) {
			return ec.getOlyGeoSelectedSegments().get(0).toGeoElement();
		}
		if (!ec.getOlyGeoSelectedLines().isEmpty()) {
			return ec.getOlyGeoSelectedLines().get(0).toGeoElement();
		}
		if (!ec.getOlyGeoSelectedConics().isEmpty()) {
			return ec.getOlyGeoSelectedConics().get(0).toGeoElement();
		}
		if (!ec.getOlyGeoSelectedGeos().isEmpty()) {
			return ec.getOlyGeoSelectedGeos().get(0);
		}
		return null;
	}

	private Point2D currentTargetWorldPoint() {
		if (hasPointSnap()) {
			return new Point2D(snapXRW, snapYRW);
		}
		return new Point2D(
				view.toRealWorldCoordX(pointerX),
				view.toRealWorldCoordY(pointerY));
	}

	private void paintInfiniteLineWithCurrentStyle(Graphics2D g2, double a, double b, double c) {
		double[] clipped = clipWorldLineToScreen(a, b, c);
		if (clipped == null) {
			return;
		}
		g2.draw(new Line2D.Double(
				view.toScreenCoordXd(clipped[0]), view.toScreenCoordYd(clipped[1]),
				view.toScreenCoordXd(clipped[2]), view.toScreenCoordYd(clipped[3])));
	}

	private double[] clipWorldLineToScreen(double a, double b, double c) {
		double xMin = view.toRealWorldCoordX(-20);
		double xMax = view.toRealWorldCoordX(view.getWidth() + 20);
		double yTop = view.toRealWorldCoordY(-20);
		double yBot = view.toRealWorldCoordY(view.getHeight() + 20);
		return OlyGeoGeometrySnapD.clipLineToRect(
				a, b, c,
				Math.min(xMin, xMax), Math.min(yTop, yBot),
				Math.max(xMin, xMax), Math.max(yTop, yBot));
	}

	private void paintPreviewPointMarker(
			Graphics2D g2, double wx, double wy, boolean withCross, Color baseColor) {
		double sx = view.toScreenCoordXd(wx);
		double sy = view.toScreenCoordYd(wy);
		g2.setColor(previewColor(baseColor, 32));
		g2.fill(new Ellipse2D.Double(sx - 5.5, sy - 5.5, 11.0, 11.0));
		g2.setColor(previewColor(baseColor, 175));
		g2.setStroke(OlyGeoPreviewGraphics2DD.PREVIEW_STROKE);
		g2.draw(new Ellipse2D.Double(sx - 5.5, sy - 5.5, 11.0, 11.0));
		if (withCross) {
			g2.setStroke(THIN_STROKE);
			g2.draw(new Line2D.Double(sx - 3.5, sy, sx + 3.5, sy));
			g2.draw(new Line2D.Double(sx, sy - 3.5, sx, sy + 3.5));
		} else {
			g2.fill(new Ellipse2D.Double(sx - 2.0, sy - 2.0, 4.0, 4.0));
		}
	}

	private void paintSmallRing(Graphics2D g2, double wx, double wy, Color baseColor) {
		double sx = view.toScreenCoordXd(wx);
		double sy = view.toScreenCoordYd(wy);
		g2.setColor(previewColor(baseColor, 165));
		g2.setStroke(THIN_STROKE);
		g2.draw(new Ellipse2D.Double(sx - 3.5, sy - 3.5, 7.0, 7.0));
	}

	private Point2D resolveLiveSnapScreenPoint() {
		int cap = Math.max(1, view.getApplication().getCapturingThreshold(PointerEventType.MOUSE));
		if (snapKind == SnapKind.EXISTING_POINT) {
			if (hoveredPoint == null) {
				return null;
			}
			GeoElement geo = hoveredPoint.toGeoElement();
			if (!isGeoAliveInView(geo)) {
				return null;
			}
			Coords c = view.getCoordsForView(hoveredPoint.getInhomCoordsInD3());
			double sx = view.toScreenCoordXd(c.getX());
			double sy = view.toScreenCoordYd(c.getY());
			double ptTol = Math.max(hoveredPoint.getPointSize(),
					DrawPoint.getSelectionThreshold(cap)) + 4.0;
			if (!Double.isFinite(sx) || !Double.isFinite(sy)
					|| Math.hypot(sx - pointerX, sy - pointerY) > ptTol) {
				return null;
			}
			return new Point2D(sx, sy);
		}
		if (snapKind == SnapKind.INTERSECTION || snapKind == SnapKind.ATTACH_CURVE) {
			double sx = view.toScreenCoordXd(snapXRW);
			double sy = view.toScreenCoordYd(snapYRW);
			double curveTol = Math.max(14.0, cap * 4.0) + 4.0;
			if (!Double.isFinite(sx) || !Double.isFinite(sy)
					|| Math.hypot(sx - pointerX, sy - pointerY) > curveTol) {
				return null;
			}
			return new Point2D(sx, sy);
		}
		return null;
	}

	private void paintSnapPrimitive(Graphics2D g2) {
		EuclidianControllerD ec = getController();
		if (ec != null && ec.isOlyGeoDragging()) {
			return;
		}
		if (hoverAlpha <= 0.02 || snapKind == SnapKind.NONE || snapKind == SnapKind.HOVER_CURVE) {
			return;
		}
		if (!isHoveredTargetAlive()) {
			clearStaleHoverOnPaint();
			return;
		}
		Point2D pt = resolveLiveSnapScreenPoint();
		if (pt == null) {
			return;
		}
		double sx = pt.x;
		double sy = pt.y;
		if (Math.abs(snapScale - 1.0) > 0.002) {
			Graphics2D scaled = (Graphics2D) g2.create();
			try {
				scaled.translate(sx, sy);
				scaled.scale(snapScale, snapScale);
				scaled.translate(-sx, -sy);
				paintSnapPrimitiveAt(scaled, sx, sy);
			} finally {
				scaled.dispose();
			}
		} else {
			paintSnapPrimitiveAt(g2, sx, sy);
		}
	}

	private void paintSnapPrimitiveAt(Graphics2D g2, double sx, double sy) {
		switch (snapKind) {
			case EXISTING_POINT:
				paintHalo(g2, sx, sy, 11.0, 0x22, 20, 105);
				break;
			case ATTACH_CURVE:
				paintHalo(g2, sx, sy, 10.0, 0x22, 20, 90);
				Ellipse2D.Double attachDot = new Ellipse2D.Double(sx - 4.5, sy - 4.5, 9.0, 9.0);
				g2.setColor(new Color(0x22, 0x22, 0x22, clampAlpha(Math.round(255 * hoverAlpha))));
				g2.fill(attachDot);
				g2.setColor(new Color(0xFF, 0xFF, 0xFF, clampAlpha(Math.round(255 * hoverAlpha))));
				g2.setStroke(RING_STROKE);
				g2.draw(attachDot);
				break;
			case INTERSECTION:
				paintHalo(g2, sx, sy, 11.0, 0x16, 20, 115);
				g2.setColor(new Color(0x16, 0x16, 0x16, clampAlpha(Math.round(220 * hoverAlpha))));
				g2.setStroke(THIN_STROKE);
				g2.draw(new Line2D.Double(sx - 15.0, sy, sx - 5.0, sy));
				g2.draw(new Line2D.Double(sx + 5.0, sy, sx + 15.0, sy));
				g2.draw(new Line2D.Double(sx, sy - 15.0, sx, sy - 5.0));
				g2.draw(new Line2D.Double(sx, sy + 5.0, sx, sy + 15.0));

				Ellipse2D.Double centerDot = new Ellipse2D.Double(sx - 4.5, sy - 4.5, 9.0, 9.0);
				g2.setColor(new Color(0xFF, 0xFF, 0xFF, clampAlpha(Math.round(255 * hoverAlpha))));
				g2.fill(centerDot);
				g2.setColor(new Color(0x16, 0x16, 0x16, clampAlpha(Math.round(255 * hoverAlpha))));
				g2.setStroke(INTERSECT_RING_STROKE);
				g2.draw(centerDot);
				break;
			default:
				break;
		}
	}

	private void paintHalo(
			Graphics2D g2, double sx, double sy, double r, int rgbVal, int fillMax, int strokeMax) {
		Ellipse2D.Double halo = new Ellipse2D.Double(sx - r, sy - r, 2.0 * r, 2.0 * r);
		g2.setColor(new Color(rgbVal, rgbVal, rgbVal, clampAlpha(Math.round(fillMax * hoverAlpha))));
		g2.fill(halo);
		g2.setColor(new Color(rgbVal, rgbVal, rgbVal, clampAlpha(Math.round(strokeMax * hoverAlpha))));
		g2.setStroke(THIN_STROKE);
		g2.draw(halo);
	}

	private void paintFloatingHint(Graphics2D g2) {
		EuclidianControllerD ec = getController();
		if (ec != null && ec.isOlyGeoDragging()) {
			return;
		}
		if (hintAlpha <= 0.02 || hintText == null || hintText.isEmpty()) {
			return;
		}
		if (!isHoveredTargetAlive()) {
			clearStaleHoverOnPaint();
			return;
		}
		int viewW = view.getWidth();
		int viewH = view.getHeight();
		if (viewW < 120 || viewH < 80) {
			return;
		}

		double anchorX = pointerX;
		double anchorY = pointerY;
		if (hasPointSnap()) {
			Point2D pt = resolveLiveSnapScreenPoint();
			if (pt != null) {
				anchorX = pt.x;
				anchorY = pt.y;
			}
		}

		g2.setFont(hintFont);
		FontMetrics fm = g2.getFontMetrics();
		int padX = 9;
		int padY = 4;
		int pillW = fm.stringWidth(hintText) + 2 * padX;
		int pillH = fm.getHeight() + 2 * padY;

		double slideOffset = 3.0 * Math.pow(1.0 - hintAlpha, 3.0);
		double targetPx = Math.max(10.0, Math.min(viewW - pillW - 10.0, anchorX + 14.0));
		double targetPy = Math.max(10.0, Math.min(viewH - pillH - 68.0, anchorY + 18.0 + slideOffset));
		hintTargetX = targetPx;
		hintTargetY = targetPy;
		if (!hintPosInitialized || Math.hypot(targetPx - hintDisplayX, targetPy - hintDisplayY) > 120.0) {
			hintDisplayX = targetPx;
			hintDisplayY = targetPy;
			hintPosInitialized = true;
		} else if (Math.abs(hintTargetX - hintDisplayX) > 0.25
				|| Math.abs(hintTargetY - hintDisplayY) > 0.25) {
			OlyGeoFrameClockD.getInstance().register(frameListener);
		}

		int px = (int) Math.round(hintDisplayX);
		int py = (int) Math.round(hintDisplayY);

		int bgAlpha = clampAlpha(Math.round(240.0 * hintAlpha));
		int borderAlpha = clampAlpha(Math.round(235.0 * hintAlpha));
		int textAlpha = clampAlpha(Math.round(245.0 * hintAlpha));
		int shadowAlpha = clampAlpha(Math.round(16.0 * hintAlpha));

		g2.setColor(new Color(0x27, 0x24, 0x1F, shadowAlpha));
		g2.fill(new RoundRectangle2D.Double(px, py + 2.0, pillW, pillH, 6.0, 6.0));

		RoundRectangle2D.Double pill = new RoundRectangle2D.Double(px, py, pillW, pillH, 5.0, 5.0);
		g2.setColor(new Color(0xFC, 0xFB, 0xF8, bgAlpha));
		g2.fill(pill);
		g2.setColor(new Color(0xDE, 0xD8, 0xCB, borderAlpha));
		g2.setStroke(THIN_STROKE);
		g2.draw(pill);

		g2.setColor(new Color(0x5E, 0x58, 0x4E, textAlpha));
		g2.drawString(hintText, px + padX, py + padY + fm.getAscent());
	}

	private static int clampAlpha(long value) {
		return (int) Math.max(0L, Math.min(255L, value));
	}

	private static boolean isPointCreatingMode(int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_POINT:
			case EuclidianConstants.MODE_POINT_ON_OBJECT:
			case EuclidianConstants.MODE_INTERSECT:
			case EuclidianConstants.MODE_JOIN:
			case EuclidianConstants.MODE_SEGMENT:
			case EuclidianConstants.MODE_SEGMENT_FIXED:
			case EuclidianConstants.MODE_RAY:
			case EuclidianConstants.MODE_VECTOR:
			case EuclidianConstants.MODE_VECTOR_FROM_POINT:
			case EuclidianConstants.MODE_POLYGON:
			case EuclidianConstants.MODE_RIGID_POLYGON:
			case EuclidianConstants.MODE_VECTOR_POLYGON:
			case EuclidianConstants.MODE_POLYLINE:
			case EuclidianConstants.MODE_REGULAR_POLYGON:
			case EuclidianConstants.MODE_CIRCLE_TWO_POINTS:
			case EuclidianConstants.MODE_CIRCLE_THREE_POINTS:
			case EuclidianConstants.MODE_CIRCLE_POINT_RADIUS:
			case EuclidianConstants.MODE_ELLIPSE_THREE_POINTS:
			case EuclidianConstants.MODE_HYPERBOLA_THREE_POINTS:
			case EuclidianConstants.MODE_CONIC_FIVE_POINTS:
			case EuclidianConstants.MODE_CIRCLE_ARC_THREE_POINTS:
			case EuclidianConstants.MODE_CIRCUMCIRCLE_ARC_THREE_POINTS:
			case EuclidianConstants.MODE_CIRCLE_SECTOR_THREE_POINTS:
			case EuclidianConstants.MODE_CIRCUMCIRCLE_SECTOR_THREE_POINTS:
			case EuclidianConstants.MODE_SEMICIRCLE:
			case EuclidianConstants.MODE_LINE_BISECTOR:
			case EuclidianConstants.MODE_ANGULAR_BISECTOR:
			case EuclidianConstants.MODE_ORTHOGONAL:
			case EuclidianConstants.MODE_PARALLEL:
			case EuclidianConstants.MODE_MIDPOINT:
			case EuclidianConstants.MODE_ANGLE:
			case EuclidianConstants.MODE_ANGLE_FIXED:
			case EuclidianConstants.MODE_ROTATE_BY_ANGLE:
			case EuclidianConstants.MODE_MIRROR_AT_POINT:
			case EuclidianConstants.MODE_DILATE_FROM_POINT:
			case EuclidianConstants.MODE_TRANSLATE_BY_VECTOR:
			case EuclidianConstants.MODE_COMPASSES:
			case EuclidianConstants.MODE_TANGENTS:
				return true;
			default:
				return false;
		}
	}

	private enum SnapKind {
		NONE,
		EXISTING_POINT,
		INTERSECTION,
		ATTACH_CURVE,
		HOVER_CURVE
	}

	private static final class Ripple {
		final double xRW;
		final double yRW;
		final long startNanos;
		final Color color;

		Ripple(double xRW, double yRW, long startNanos, Color color) {
			this.xRW = xRW;
			this.yRW = yRW;
			this.startNanos = startNanos;
			this.color = color;
		}
	}

	private static final class IntersectionMatch {
		final Point2D point;
		final GeoElement curve1;
		final GeoElement curve2;

		IntersectionMatch(Point2D point, GeoElement curve1, GeoElement curve2) {
			this.point = point;
			this.curve1 = curve1;
			this.curve2 = curve2;
		}
	}
}
