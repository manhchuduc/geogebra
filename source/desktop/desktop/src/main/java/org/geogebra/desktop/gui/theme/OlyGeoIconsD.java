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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.desktop.main.ScaledIcon;

/**
 * Generates minimalist, HiDPI-aware vector line icons matching olyGeo's
 * geometric iconography for toolbar modes and desktop UI controls.
 */
public final class OlyGeoIconsD {

	private static final float BASE_VIEWBOX = 24f;
	private static final float STROKE_MAIN = 1.65f;
	private static final float STROKE_THIN = 1.3f;

	private static final Map<String, ScaledIcon> ICON_CACHE = new ConcurrentHashMap<>();

	/**
	 * UI control icons not tied to a single Euclidian tool mode.
	 */
	public enum UiIcon {
		UNDO,
		REDO,
		SETTINGS,
		HELP,
		AXES,
		GRID,
		HOME,
		MAGNET,
		FIX_LOCKED,
		FIX_UNLOCKED,
		CHEVRON_DOWN,
		CHEVRON_RIGHT,
		CHEVRON_LEFT,
		CLOSE,
		MAXIMIZE,
		UNMAXIMIZE,
		UNDOCK,
		DOCK_IN,
		AUXILIARY,
		SORT,
		FORMULA,
		CUSTOM_TOOL
	}

	@FunctionalInterface
	private interface VectorPainter {
		void paint(Graphics2D g2, Color ink);
	}

	private OlyGeoIconsD() {
	}

	/**
	 * Creates or retrieves a cached HiDPI vector icon for a desktop UI control.
	 *
	 * @param icon UI icon kind
	 * @param logicalSize logical size in Swing pixels
	 * @param pixelRatio display scale factor
	 * @param ink foreground stroke color
	 * @return scaled vector icon
	 */
	public static ScaledIcon createUiIcon(
			UiIcon icon, int logicalSize, double pixelRatio, Color ink) {
		if (icon == null) {
			return null;
		}
		Color color = ink != null ? ink : OlyGeoThemeD.INK_PRIMARY;
		double ratio = Math.max(1.0, pixelRatio);
		int px = Math.max(1, (int) Math.round(logicalSize * ratio));
		String key = "UI:" + icon.name() + ':' + logicalSize + ':' + px + ':' + color.getRGB();
		return ICON_CACHE.computeIfAbsent(key, ignored ->
				renderIcon(logicalSize, px, color, (g2, c) -> drawUiIcon(g2, c, icon)));
	}

	/**
	 * Creates or retrieves a cached HiDPI vector icon for a standard 2D
	 * Euclidian toolbar mode, or {@code null} if the mode uses a legacy fallback.
	 *
	 * @param mode GeoGebra mode ID
	 * @param logicalSize logical size in Swing pixels
	 * @param pixelRatio display scale factor
	 * @param ink foreground stroke color
	 * @return scaled vector icon, or null when unsupported
	 */
	public static ScaledIcon createModeIcon(
			int mode, int logicalSize, double pixelRatio, Color ink) {
		Color color = ink != null ? ink : OlyGeoThemeD.INK_PRIMARY;
		double ratio = Math.max(1.0, pixelRatio);
		int px = Math.max(1, (int) Math.round(logicalSize * ratio));
		String key = "MODE:" + mode + ':' + logicalSize + ':' + px + ':' + color.getRGB();
		ScaledIcon cached = ICON_CACHE.get(key);
		if (cached != null) {
			return cached;
		}
		VectorPainter painter = resolveModePainter(mode);
		if (painter == null) {
			return null;
		}
		ScaledIcon created = renderIcon(logicalSize, px, color, painter);
		ICON_CACHE.putIfAbsent(key, created);
		return created;
	}

	private static ScaledIcon renderIcon(
			int logicalSize, int px, Color ink, VectorPainter painter) {
		BufferedImage image = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = image.createGraphics();
		try {
			g2.setRenderingHint(
					RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(
					RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g2.setRenderingHint(
					RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			double scale = px / (double) BASE_VIEWBOX;
			g2.scale(scale, scale);
			g2.setStroke(mainStroke());
			g2.setColor(ink);
			painter.paint(g2, ink);
		} finally {
			g2.dispose();
		}
		return new ScaledIcon(image, (double) px / logicalSize);
	}

	private static BasicStroke mainStroke() {
		return new BasicStroke(STROKE_MAIN, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	}

	private static BasicStroke thinStroke() {
		return new BasicStroke(STROKE_THIN, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	}

	private static BasicStroke dashedStroke() {
		return new BasicStroke(
				1.35f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f, new float[] {2.4f, 2.6f}, 0f);
	}

	private static Color softFill(Color ink) {
		return new Color(ink.getRed(), ink.getGreen(), ink.getBlue(), 26);
	}

	private static void line(Graphics2D g2, double x1, double y1, double x2, double y2) {
		g2.draw(new Line2D.Double(x1, y1, x2, y2));
	}

	private static void dashedLine(Graphics2D g2, double x1, double y1, double x2, double y2) {
		Stroke prev = g2.getStroke();
		g2.setStroke(dashedStroke());
		line(g2, x1, y1, x2, y2);
		g2.setStroke(prev);
	}

	private static void circle(Graphics2D g2, double cx, double cy, double r) {
		g2.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
	}

	private static void solidDot(Graphics2D g2, double cx, double cy, double r, Color ink) {
		g2.setColor(ink);
		g2.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
	}

	private static void openDot(Graphics2D g2, double cx, double cy, double r, Color ink) {
		Ellipse2D.Double dot = new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
		g2.setColor(OlyGeoThemeD.SURFACE_WHITE);
		g2.fill(dot);
		g2.setColor(ink);
		g2.draw(dot);
	}

	private static void arrowHead(
			Graphics2D g2, double tipX, double tipY, double fromX, double fromY, double size) {
		double angle = Math.atan2(tipY - fromY, tipX - fromX);
		double spread = Math.PI / 5.2;
		line(g2, tipX, tipY,
				tipX - size * Math.cos(angle - spread), tipY - size * Math.sin(angle - spread));
		line(g2, tipX, tipY,
				tipX - size * Math.cos(angle + spread), tipY - size * Math.sin(angle + spread));
	}

	private static void centeredText(
			Graphics2D g2, String text, double cx, double cy, float fontSize, boolean bold) {
		Font prev = g2.getFont();
		Font font = new Font(
				OlyGeoThemeD.getPreferredUiFontFamily(),
				bold ? Font.BOLD : Font.PLAIN,
				Math.round(fontSize)).deriveFont(fontSize);
		g2.setFont(font);
		FontMetrics fm = g2.getFontMetrics();
		float tx = (float) (cx - fm.stringWidth(text) / 2.0);
		float ty = (float) (cy + (fm.getAscent() - fm.getDescent()) / 2.0);
		g2.drawString(text, tx, ty);
		g2.setFont(prev);
	}

	private static void drawUiIcon(Graphics2D g2, Color ink, UiIcon icon) {
		switch (icon) {
			case UNDO:
				drawUndoRedo(g2, true);
				break;
			case REDO:
				drawUndoRedo(g2, false);
				break;
			case SETTINGS:
				drawSlidersSettings(g2, ink);
				break;
			case HELP:
				circle(g2, 12, 12, 8.2);
				Path2D.Double q = new Path2D.Double();
				q.moveTo(9.8, 9.4);
				q.curveTo(9.8, 7.2, 14.3, 7.2, 14.3, 9.7);
				q.curveTo(14.3, 11.4, 12.0, 11.6, 12.0, 13.4);
				g2.draw(q);
				solidDot(g2, 12.0, 16.4, 1.0, ink);
				break;
			case AXES:
				line(g2, 6, 4.5, 6, 18.5);
				arrowHead(g2, 6, 4.0, 6, 9, 3.3);
				line(g2, 5.5, 18, 19.5, 18);
				arrowHead(g2, 20.0, 18, 15, 18, 3.3);
				line(g2, 10.5, 16.5, 10.5, 19.5);
				line(g2, 15, 16.5, 15, 19.5);
				line(g2, 4.5, 9, 7.5, 9);
				line(g2, 4.5, 13.5, 7.5, 13.5);
				break;
			case GRID:
				g2.draw(new RoundRectangle2D.Double(4.5, 4.5, 15, 15, 2.2, 2.2));
				Stroke prev = g2.getStroke();
				g2.setStroke(thinStroke());
				line(g2, 9.5, 4.8, 9.5, 19.2);
				line(g2, 14.5, 4.8, 14.5, 19.2);
				line(g2, 4.8, 9.5, 19.2, 9.5);
				line(g2, 4.8, 14.5, 19.2, 14.5);
				g2.setStroke(prev);
				break;
			case HOME:
				drawHomeIcon(g2);
				break;
			case MAGNET:
				Path2D.Double mag = new Path2D.Double();
				mag.moveTo(6.5, 5.5);
				mag.lineTo(6.5, 13.0);
				mag.curveTo(6.5, 20.5, 17.5, 20.5, 17.5, 13.0);
				mag.lineTo(17.5, 5.5);
				g2.draw(mag);
				line(g2, 4.8, 8.8, 8.2, 8.8);
				line(g2, 15.8, 8.8, 19.2, 8.8);
				break;
			case FIX_LOCKED:
			case FIX_UNLOCKED:
				drawLockIcon(g2, icon == UiIcon.FIX_LOCKED);
				break;
			case CHEVRON_DOWN:
				drawChevron(g2, 0);
				break;
			case CHEVRON_RIGHT:
				drawChevron(g2, 1);
				break;
			case CHEVRON_LEFT:
				drawChevron(g2, -1);
				break;
			case CLOSE:
				line(g2, 7.0, 7.0, 17.0, 17.0);
				line(g2, 17.0, 7.0, 7.0, 17.0);
				break;
			case MAXIMIZE:
			case UNMAXIMIZE:
				drawMaximizeIcon(g2, icon == UiIcon.UNMAXIMIZE);
				break;
			case UNDOCK:
				g2.draw(new RoundRectangle2D.Double(4.5, 6.5, 13, 13, 2.2, 2.2));
				line(g2, 12.0, 12.0, 19.0, 5.0);
				line(g2, 14.0, 5.0, 19.0, 5.0);
				line(g2, 19.0, 5.0, 19.0, 10.0);
				break;
			case DOCK_IN:
				g2.draw(new RoundRectangle2D.Double(4.5, 5.5, 14, 14, 2.2, 2.2));
				line(g2, 18.0, 6.0, 10.5, 13.5);
				line(g2, 10.5, 9.0, 10.5, 13.5);
				line(g2, 10.5, 13.5, 15.0, 13.5);
				break;
			case AUXILIARY:
				Path2D.Double eye = new Path2D.Double();
				eye.moveTo(3.5, 12.0);
				eye.quadTo(12.0, 4.5, 20.5, 12.0);
				eye.quadTo(12.0, 19.5, 3.5, 12.0);
				g2.draw(eye);
				circle(g2, 12.0, 12.0, 2.6);
				break;
			case SORT:
				line(g2, 5.0, 7.0, 13.5, 7.0);
				line(g2, 5.0, 12.0, 11.5, 12.0);
				line(g2, 5.0, 17.0, 10.0, 17.0);
				line(g2, 17.0, 6.5, 17.0, 17.5);
				arrowHead(g2, 17.0, 18.0, 17.0, 12.0, 3.2);
				break;
			case FORMULA:
				centeredText(g2, "f(x)", 12.0, 12.2, 9.5f, true);
				break;
			case CUSTOM_TOOL:
				drawWrench(g2);
				break;
			default:
				break;
		}
	}

	private static void drawUndoRedo(Graphics2D g2, boolean isUndo) {
		Path2D.Double curve = new Path2D.Double();
		if (isUndo) {
			curve.moveTo(6.0, 9.5);
			curve.lineTo(13.5, 9.5);
			curve.curveTo(18.5, 9.5, 19.2, 17.2, 14.2, 17.5);
			curve.lineTo(8.5, 17.5);
			g2.draw(curve);
			arrowHead(g2, 5.5, 9.5, 10.0, 9.5, 3.8);
		} else {
			curve.moveTo(18.0, 9.5);
			curve.lineTo(10.5, 9.5);
			curve.curveTo(5.5, 9.5, 4.8, 17.2, 9.8, 17.5);
			curve.lineTo(15.5, 17.5);
			g2.draw(curve);
			arrowHead(g2, 18.5, 9.5, 14.0, 9.5, 3.8);
		}
	}

	private static void drawSlidersSettings(Graphics2D g2, Color ink) {
		line(g2, 4.5, 7.0, 19.5, 7.0);
		line(g2, 4.5, 12.0, 19.5, 12.0);
		line(g2, 4.5, 17.0, 19.5, 17.0);
		openDot(g2, 9.0, 7.0, 2.0, ink);
		openDot(g2, 15.5, 12.0, 2.0, ink);
		openDot(g2, 10.5, 17.0, 2.0, ink);
	}

	private static void drawHomeIcon(Graphics2D g2) {
		Path2D.Double roof = new Path2D.Double();
		roof.moveTo(3.5, 11.2);
		roof.lineTo(12.0, 3.8);
		roof.lineTo(20.5, 11.2);
		g2.draw(roof);

		Path2D.Double walls = new Path2D.Double();
		walls.moveTo(6.2, 9.4);
		walls.lineTo(6.2, 19.6);
		walls.lineTo(17.8, 19.6);
		walls.lineTo(17.8, 9.4);
		g2.draw(walls);

		Path2D.Double door = new Path2D.Double();
		door.moveTo(9.5, 19.6);
		door.lineTo(9.5, 13.5);
		door.lineTo(14.5, 13.5);
		door.lineTo(14.5, 19.6);
		g2.draw(door);
	}

	private static void drawLockIcon(Graphics2D g2, boolean locked) {
		g2.draw(new RoundRectangle2D.Double(6.0, 11.0, 12.0, 8.5, 2.4, 2.4));
		if (locked) {
			g2.draw(new Arc2D.Double(8.2, 5.0, 7.6, 10.0, 0, 180, Arc2D.OPEN));
		} else {
			g2.draw(new Arc2D.Double(10.0, 4.5, 7.6, 9.5, 10, 170, Arc2D.OPEN));
		}
	}

	private static void drawChevron(Graphics2D g2, int direction) {
		Path2D.Double chev = new Path2D.Double();
		if (direction == 0) {
			chev.moveTo(6.5, 9.2);
			chev.lineTo(12.0, 14.8);
			chev.lineTo(17.5, 9.2);
		} else if (direction > 0) {
			chev.moveTo(9.2, 6.5);
			chev.lineTo(14.8, 12.0);
			chev.lineTo(9.2, 17.5);
		} else {
			chev.moveTo(14.8, 6.5);
			chev.lineTo(9.2, 12.0);
			chev.lineTo(14.8, 17.5);
		}
		g2.draw(chev);
	}

	private static void drawMaximizeIcon(Graphics2D g2, boolean unmaximize) {
		if (unmaximize) {
			g2.draw(new RoundRectangle2D.Double(5.5, 8.5, 9.5, 9.5, 1.8, 1.8));
			Path2D.Double back = new Path2D.Double();
			back.moveTo(9.0, 8.2);
			back.lineTo(9.0, 5.5);
			back.lineTo(18.5, 5.5);
			back.lineTo(18.5, 15.0);
			back.lineTo(15.2, 15.0);
			g2.draw(back);
		} else {
			g2.draw(new RoundRectangle2D.Double(5.5, 5.5, 13.0, 13.0, 2.0, 2.0));
		}
	}

	private static void drawWrench(Graphics2D g2) {
		Path2D.Double p = new Path2D.Double();
		p.moveTo(14.8, 5.0);
		p.curveTo(12.0, 4.8, 10.5, 7.8, 12.2, 10.0);
		p.lineTo(5.5, 16.7);
		p.curveTo(4.6, 17.6, 6.2, 19.4, 7.3, 18.5);
		p.lineTo(14.0, 11.8);
		p.curveTo(16.2, 13.5, 19.2, 12.0, 19.0, 9.2);
		p.lineTo(16.0, 10.2);
		p.lineTo(13.8, 8.0);
		p.closePath();
		g2.draw(p);
	}

	private static VectorPainter resolveModePainter(int mode) {
		VectorPainter painter = resolveMoveOrPointOrLine(mode);
		if (painter != null) {
			return painter;
		}
		painter = resolveConstructOrPolyOrCircle(mode);
		if (painter != null) {
			return painter;
		}
		return resolveConicMeasureTransformUi(mode);
	}

	private static VectorPainter resolveMoveOrPointOrLine(int mode) {
		return switch (mode) {
			case EuclidianConstants.MODE_MOVE,
					EuclidianConstants.MODE_MOVE_ROTATE,
					EuclidianConstants.MODE_SELECT,
					EuclidianConstants.MODE_FREEHAND_SHAPE,
					EuclidianConstants.MODE_PEN -> (g2, ink) -> drawMoveGroup(g2, ink, mode);
			case EuclidianConstants.MODE_POINT,
					EuclidianConstants.MODE_POINT_ON_OBJECT,
					EuclidianConstants.MODE_ATTACH_DETACH,
					EuclidianConstants.MODE_INTERSECT,
					EuclidianConstants.MODE_MIDPOINT,
					EuclidianConstants.MODE_COMPLEX_NUMBER,
					EuclidianConstants.MODE_EXTREMUM,
					EuclidianConstants.MODE_ROOTS -> (g2, ink) -> drawPointGroup(g2, ink, mode);
			case EuclidianConstants.MODE_JOIN,
					EuclidianConstants.MODE_SEGMENT,
					EuclidianConstants.MODE_SEGMENT_FIXED,
					EuclidianConstants.MODE_RAY,
					EuclidianConstants.MODE_POLYLINE,
					EuclidianConstants.MODE_VECTOR,
					EuclidianConstants.MODE_VECTOR_FROM_POINT -> (g2, ink) -> drawLineGroup(g2, ink, mode);
			default -> null;
		};
	}

	private static VectorPainter resolveConstructOrPolyOrCircle(int mode) {
		return switch (mode) {
			case EuclidianConstants.MODE_ORTHOGONAL,
					EuclidianConstants.MODE_PARALLEL,
					EuclidianConstants.MODE_LINE_BISECTOR,
					EuclidianConstants.MODE_ANGULAR_BISECTOR,
					EuclidianConstants.MODE_TANGENTS,
					EuclidianConstants.MODE_POLAR_DIAMETER,
					EuclidianConstants.MODE_FITLINE,
					EuclidianConstants.MODE_LOCUS -> (g2, ink) -> drawConstructGroup(g2, ink, mode);
			case EuclidianConstants.MODE_POLYGON,
					EuclidianConstants.MODE_REGULAR_POLYGON,
					EuclidianConstants.MODE_RIGID_POLYGON,
					EuclidianConstants.MODE_VECTOR_POLYGON -> (g2, ink) -> drawPolygonGroup(g2, ink, mode);
			case EuclidianConstants.MODE_CIRCLE_TWO_POINTS,
					EuclidianConstants.MODE_CIRCLE_POINT_RADIUS,
					EuclidianConstants.MODE_COMPASSES,
					EuclidianConstants.MODE_CIRCLE_THREE_POINTS,
					EuclidianConstants.MODE_SEMICIRCLE,
					EuclidianConstants.MODE_CIRCLE_ARC_THREE_POINTS,
					EuclidianConstants.MODE_CIRCUMCIRCLE_ARC_THREE_POINTS,
					EuclidianConstants.MODE_CIRCLE_SECTOR_THREE_POINTS,
					EuclidianConstants.MODE_CIRCUMCIRCLE_SECTOR_THREE_POINTS ->
					(g2, ink) -> drawCircleGroup(g2, ink, mode);
			default -> null;
		};
	}

	private static VectorPainter resolveConicMeasureTransformUi(int mode) {
		return switch (mode) {
			case EuclidianConstants.MODE_ELLIPSE_THREE_POINTS,
					EuclidianConstants.MODE_HYPERBOLA_THREE_POINTS,
					EuclidianConstants.MODE_PARABOLA,
					EuclidianConstants.MODE_CONIC_FIVE_POINTS -> (g2, ink) -> drawConicGroup(g2, ink, mode);
			case EuclidianConstants.MODE_ANGLE,
					EuclidianConstants.MODE_ANGLE_FIXED,
					EuclidianConstants.MODE_DISTANCE,
					EuclidianConstants.MODE_AREA,
					EuclidianConstants.MODE_SLOPE,
					EuclidianConstants.MODE_CREATE_LIST,
					EuclidianConstants.MODE_RELATION,
					EuclidianConstants.MODE_FUNCTION_INSPECTOR ->
					(g2, ink) -> drawMeasureGroup(g2, ink, mode);
			case EuclidianConstants.MODE_MIRROR_AT_LINE,
					EuclidianConstants.MODE_MIRROR_AT_POINT,
					EuclidianConstants.MODE_MIRROR_AT_CIRCLE,
					EuclidianConstants.MODE_ROTATE_BY_ANGLE,
					EuclidianConstants.MODE_TRANSLATE_BY_VECTOR,
					EuclidianConstants.MODE_DILATE_FROM_POINT ->
					(g2, ink) -> drawTransformGroup(g2, ink, mode);
			case EuclidianConstants.MODE_SLIDER,
					EuclidianConstants.MODE_TEXT,
					EuclidianConstants.MODE_IMAGE,
					EuclidianConstants.MODE_BUTTON_ACTION,
					EuclidianConstants.MODE_SHOW_HIDE_CHECKBOX,
					EuclidianConstants.MODE_TEXTFIELD_ACTION ->
					(g2, ink) -> drawInteractiveGroup(g2, ink, mode);
			case EuclidianConstants.MODE_TRANSLATE_VIEW,
					EuclidianConstants.MODE_ZOOM_IN,
					EuclidianConstants.MODE_ZOOM_OUT,
					EuclidianConstants.MODE_SHOW_HIDE_OBJECT,
					EuclidianConstants.MODE_SHOW_HIDE_LABEL,
					EuclidianConstants.MODE_COPY_VISUAL_STYLE,
					EuclidianConstants.MODE_DELETE -> (g2, ink) -> drawViewGroup(g2, ink, mode);
			default -> null;
		};
	}

	private static void drawMoveGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_MOVE:
				Path2D.Double cursor = new Path2D.Double();
				cursor.moveTo(6.0, 3.2);
				cursor.lineTo(18.2, 12.2);
				cursor.lineTo(11.3, 13.2);
				cursor.lineTo(8.2, 20.2);
				cursor.closePath();
				g2.setColor(OlyGeoThemeD.SURFACE_WHITE);
				g2.fill(cursor);
				g2.setColor(ink);
				g2.draw(cursor);
				break;
			case EuclidianConstants.MODE_MOVE_ROTATE:
				g2.draw(new Arc2D.Double(5.0, 5.0, 14.0, 14.0, 35, 290, Arc2D.OPEN));
				arrowHead(g2, 17.8, 8.2, 14.5, 4.6, 3.4);
				openDot(g2, 12.0, 12.0, 2.1, ink);
				break;
			case EuclidianConstants.MODE_SELECT:
				dashedLine(g2, 4.5, 5.0, 18.0, 5.0);
				dashedLine(g2, 4.5, 5.0, 4.5, 17.5);
				dashedLine(g2, 4.5, 17.5, 11.5, 17.5);
				dashedLine(g2, 18.0, 5.0, 18.0, 11.5);
				Path2D.Double mini = new Path2D.Double();
				mini.moveTo(13.0, 12.0);
				mini.lineTo(20.0, 16.5);
				mini.lineTo(16.0, 17.2);
				mini.lineTo(14.5, 20.5);
				mini.closePath();
				g2.draw(mini);
				break;
			case EuclidianConstants.MODE_FREEHAND_SHAPE:
				Path2D.Double free = new Path2D.Double();
				free.moveTo(5.0, 16.5);
				free.curveTo(8.5, 5.0, 11.5, 5.0, 13.5, 15.5);
				free.lineTo(19.5, 14.5);
				g2.draw(free);
				dashedLine(g2, 5.0, 18.5, 19.0, 18.5);
				break;
			case EuclidianConstants.MODE_PEN:
				Path2D.Double pen = new Path2D.Double();
				pen.moveTo(16.5, 4.2);
				pen.lineTo(19.8, 7.5);
				pen.lineTo(8.5, 18.8);
				pen.lineTo(4.2, 19.8);
				pen.lineTo(5.2, 15.5);
				pen.closePath();
				g2.draw(pen);
				line(g2, 14.2, 6.5, 17.5, 9.8);
				break;
			default:
				break;
		}
	}

	private static void drawPointGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_POINT:
				openDot(g2, 12.0, 12.0, 3.0, ink);
				break;
			case EuclidianConstants.MODE_POINT_ON_OBJECT:
				line(g2, 4.5, 19.0, 19.5, 5.0);
				openDot(g2, 12.0, 12.0, 2.7, ink);
				break;
			case EuclidianConstants.MODE_ATTACH_DETACH:
				line(g2, 4.5, 17.5, 17.5, 4.5);
				solidDot(g2, 11.0, 11.0, 2.4, ink);
				line(g2, 14.5, 14.5, 18.5, 18.5);
				arrowHead(g2, 19.0, 19.0, 15.5, 15.5, 3.0);
				break;
			case EuclidianConstants.MODE_INTERSECT:
				line(g2, 4.8, 19.2, 19.2, 4.8);
				line(g2, 4.8, 5.8, 19.2, 18.2);
				solidDot(g2, 12.0, 12.0, 2.8, ink);
				break;
			case EuclidianConstants.MODE_MIDPOINT:
				line(g2, 5.0, 18.0, 19.0, 6.0);
				openDot(g2, 5.5, 17.6, 2.1, ink);
				openDot(g2, 18.5, 6.4, 2.1, ink);
				solidDot(g2, 12.0, 12.0, 2.8, ink);
				break;
			case EuclidianConstants.MODE_COMPLEX_NUMBER:
				line(g2, 5.5, 4.5, 5.5, 19.0);
				line(g2, 4.5, 17.5, 19.5, 17.5);
				dashedLine(g2, 15.5, 17.5, 15.5, 8.0);
				openDot(g2, 15.5, 8.0, 2.3, ink);
				centeredText(g2, "i", 9.8, 8.2, 8.5f, true);
				break;
			case EuclidianConstants.MODE_EXTREMUM:
				g2.draw(new QuadCurve2D.Double(4.5, 19.0, 12.0, 2.0, 19.5, 19.0));
				dashedLine(g2, 7.0, 9.6, 17.0, 9.6);
				solidDot(g2, 12.0, 9.6, 2.5, ink);
				break;
			case EuclidianConstants.MODE_ROOTS:
				line(g2, 3.5, 13.5, 20.5, 13.5);
				g2.draw(new QuadCurve2D.Double(5.5, 7.5, 12.0, 22.0, 18.5, 7.5));
				solidDot(g2, 8.1, 13.5, 2.2, ink);
				solidDot(g2, 15.9, 13.5, 2.2, ink);
				break;
			default:
				break;
		}
	}

	private static void drawLineGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_JOIN:
				line(g2, 3.8, 20.2, 20.2, 3.8);
				openDot(g2, 8.0, 16.0, 2.2, ink);
				openDot(g2, 16.0, 8.0, 2.2, ink);
				break;
			case EuclidianConstants.MODE_SEGMENT:
				line(g2, 5.5, 18.5, 18.5, 5.5);
				openDot(g2, 5.5, 18.5, 2.2, ink);
				openDot(g2, 18.5, 5.5, 2.2, ink);
				break;
			case EuclidianConstants.MODE_SEGMENT_FIXED:
				line(g2, 5.0, 14.5, 19.0, 14.5);
				openDot(g2, 5.0, 14.5, 2.1, ink);
				openDot(g2, 19.0, 14.5, 2.1, ink);
				Stroke prev = g2.getStroke();
				g2.setStroke(thinStroke());
				line(g2, 6.5, 8.0, 17.5, 8.0);
				line(g2, 6.5, 6.5, 6.5, 9.5);
				line(g2, 17.5, 6.5, 17.5, 9.5);
				g2.setStroke(prev);
				break;
			case EuclidianConstants.MODE_RAY:
				line(g2, 5.5, 18.5, 20.0, 4.0);
				arrowHead(g2, 20.2, 3.8, 15.0, 9.0, 3.5);
				openDot(g2, 5.5, 18.5, 2.2, ink);
				openDot(g2, 12.2, 11.8, 2.1, ink);
				break;
			case EuclidianConstants.MODE_POLYLINE:
				Path2D.Double pl = new Path2D.Double();
				pl.moveTo(4.5, 17.5);
				pl.lineTo(9.0, 7.0);
				pl.lineTo(15.0, 15.5);
				pl.lineTo(19.5, 6.0);
				g2.draw(pl);
				openDot(g2, 4.5, 17.5, 1.9, ink);
				openDot(g2, 9.0, 7.0, 1.9, ink);
				openDot(g2, 15.0, 15.5, 1.9, ink);
				openDot(g2, 19.5, 6.0, 1.9, ink);
				break;
			case EuclidianConstants.MODE_VECTOR:
				line(g2, 5.5, 18.5, 18.8, 5.2);
				arrowHead(g2, 19.2, 4.8, 13.0, 11.0, 4.3);
				openDot(g2, 5.5, 18.5, 2.2, ink);
				break;
			case EuclidianConstants.MODE_VECTOR_FROM_POINT:
				dashedLine(g2, 4.5, 12.5, 12.5, 4.5);
				arrowHead(g2, 12.8, 4.2, 8.5, 8.5, 3.2);
				line(g2, 9.5, 19.0, 19.0, 9.5);
				arrowHead(g2, 19.3, 9.2, 14.0, 14.5, 3.8);
				openDot(g2, 9.5, 19.0, 2.1, ink);
				break;
			default:
				break;
		}
	}

	private static void drawConstructGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_ORTHOGONAL:
				line(g2, 4.0, 17.5, 20.0, 17.5);
				line(g2, 12.0, 4.0, 12.0, 20.0);
				Stroke prev = g2.getStroke();
				g2.setStroke(thinStroke());
				line(g2, 12.0, 13.8, 15.7, 13.8);
				line(g2, 15.7, 13.8, 15.7, 17.5);
				g2.setStroke(prev);
				openDot(g2, 12.0, 8.2, 2.2, ink);
				break;
			case EuclidianConstants.MODE_PARALLEL:
				line(g2, 4.5, 19.5, 16.5, 7.5);
				line(g2, 7.5, 16.5, 19.5, 4.5);
				openDot(g2, 11.5, 12.5, 2.2, ink);
				break;
			case EuclidianConstants.MODE_LINE_BISECTOR:
				line(g2, 4.5, 12.0, 19.5, 12.0);
				line(g2, 12.0, 4.0, 12.0, 20.0);
				openDot(g2, 5.2, 12.0, 2.1, ink);
				openDot(g2, 18.8, 12.0, 2.1, ink);
				break;
			case EuclidianConstants.MODE_ANGULAR_BISECTOR:
				line(g2, 4.5, 17.5, 19.5, 17.5);
				line(g2, 4.5, 17.5, 15.5, 4.5);
				dashedLine(g2, 4.5, 17.5, 19.5, 9.0);
				g2.draw(new Arc2D.Double(0.0, 13.0, 9.0, 9.0, 0, 50, Arc2D.OPEN));
				openDot(g2, 4.5, 17.5, 2.1, ink);
				break;
			case EuclidianConstants.MODE_TANGENTS:
				circle(g2, 10.5, 13.5, 5.8);
				line(g2, 5.5, 7.8, 19.5, 7.8);
				solidDot(g2, 10.5, 7.7, 2.2, ink);
				openDot(g2, 18.2, 7.8, 2.0, ink);
				break;
			case EuclidianConstants.MODE_POLAR_DIAMETER:
				circle(g2, 9.5, 12.0, 5.5);
				line(g2, 11.2, 4.5, 11.2, 19.5);
				openDot(g2, 19.5, 12.0, 2.2, ink);
				break;
			case EuclidianConstants.MODE_FITLINE:
				line(g2, 4.5, 18.5, 19.5, 5.5);
				openDot(g2, 7.5, 13.0, 1.7, ink);
				openDot(g2, 10.5, 16.2, 1.7, ink);
				openDot(g2, 14.0, 7.5, 1.7, ink);
				openDot(g2, 17.2, 10.8, 1.7, ink);
				break;
			case EuclidianConstants.MODE_LOCUS:
				g2.draw(new QuadCurve2D.Double(4.5, 17.0, 12.0, 3.0, 19.5, 17.0));
				openDot(g2, 12.0, 10.0, 2.2, ink);
				openDot(g2, 12.0, 18.0, 2.0, ink);
				dashedLine(g2, 12.0, 10.0, 12.0, 18.0);
				break;
			default:
				break;
		}
	}

	private static void drawPolygonGroup(Graphics2D g2, Color ink, int mode) {
		Path2D.Double poly = new Path2D.Double();
		switch (mode) {
			case EuclidianConstants.MODE_POLYGON:
				poly.moveTo(5.0, 18.5);
				poly.lineTo(11.5, 5.2);
				poly.lineTo(19.2, 15.8);
				poly.closePath();
				g2.setColor(softFill(ink));
				g2.fill(poly);
				g2.setColor(ink);
				g2.draw(poly);
				openDot(g2, 5.0, 18.5, 2.0, ink);
				openDot(g2, 11.5, 5.2, 2.0, ink);
				openDot(g2, 19.2, 15.8, 2.0, ink);
				break;
			case EuclidianConstants.MODE_REGULAR_POLYGON:
				for (int i = 0; i < 5; i++) {
					double angle = -Math.PI / 2.0 + i * (2.0 * Math.PI / 5.0);
					double px = 12.0 + 7.2 * Math.cos(angle);
					double py = 12.5 + 7.2 * Math.sin(angle);
					if (i == 0) {
						poly.moveTo(px, py);
					} else {
						poly.lineTo(px, py);
					}
				}
				poly.closePath();
				g2.setColor(softFill(ink));
				g2.fill(poly);
				g2.setColor(ink);
				g2.draw(poly);
				openDot(g2, 7.8, 18.3, 2.0, ink);
				openDot(g2, 16.2, 18.3, 2.0, ink);
				break;
			case EuclidianConstants.MODE_RIGID_POLYGON:
				poly.moveTo(5.2, 18.2);
				poly.lineTo(12.0, 5.2);
				poly.lineTo(18.8, 18.2);
				poly.closePath();
				g2.setColor(softFill(ink));
				g2.fill(poly);
				g2.setColor(ink);
				g2.draw(poly);
				openDot(g2, 5.2, 18.2, 2.0, ink);
				openDot(g2, 18.8, 18.2, 2.0, ink);
				solidDot(g2, 12.0, 5.2, 2.0, ink);
				break;
			case EuclidianConstants.MODE_VECTOR_POLYGON:
				poly.moveTo(4.8, 17.5);
				poly.lineTo(9.8, 6.2);
				poly.lineTo(15.2, 17.5);
				poly.closePath();
				g2.setColor(softFill(ink));
				g2.fill(poly);
				g2.setColor(ink);
				g2.draw(poly);
				line(g2, 14.5, 9.0, 20.0, 9.0);
				arrowHead(g2, 20.2, 9.0, 16.5, 9.0, 2.8);
				openDot(g2, 4.8, 17.5, 1.9, ink);
				break;
			default:
				break;
		}
	}

	private static void drawCircleGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_CIRCLE_TWO_POINTS:
				circle(g2, 12.0, 12.0, 7.2);
				solidDot(g2, 12.0, 12.0, 2.1, ink);
				openDot(g2, 17.1, 6.9, 2.0, ink);
				break;
			case EuclidianConstants.MODE_CIRCLE_POINT_RADIUS:
				circle(g2, 12.0, 12.0, 7.2);
				line(g2, 12.0, 12.0, 19.2, 12.0);
				solidDot(g2, 12.0, 12.0, 2.1, ink);
				break;
			case EuclidianConstants.MODE_COMPASSES:
				line(g2, 12.0, 4.2, 7.0, 18.8);
				line(g2, 12.0, 4.2, 17.0, 18.8);
				circle(g2, 12.0, 6.0, 1.8);
				g2.draw(new Arc2D.Double(6.0, 11.0, 12.0, 8.0, 200, 140, Arc2D.OPEN));
				break;
			case EuclidianConstants.MODE_CIRCLE_THREE_POINTS:
				circle(g2, 12.0, 12.0, 7.2);
				openDot(g2, 12.0, 4.8, 2.0, ink);
				openDot(g2, 5.8, 15.6, 2.0, ink);
				openDot(g2, 18.2, 15.6, 2.0, ink);
				break;
			case EuclidianConstants.MODE_SEMICIRCLE:
				g2.draw(new Arc2D.Double(4.8, 8.0, 14.4, 14.4, 0, 180, Arc2D.OPEN));
				dashedLine(g2, 4.8, 15.2, 19.2, 15.2);
				openDot(g2, 4.8, 15.2, 2.0, ink);
				openDot(g2, 19.2, 15.2, 2.0, ink);
				break;
			case EuclidianConstants.MODE_CIRCLE_ARC_THREE_POINTS:
				g2.draw(new Arc2D.Double(4.5, 5.5, 15.0, 15.0, 15, 130, Arc2D.OPEN));
				solidDot(g2, 12.0, 13.0, 2.0, ink);
				openDot(g2, 19.2, 11.1, 2.0, ink);
				openDot(g2, 5.9, 8.7, 2.0, ink);
				break;
			case EuclidianConstants.MODE_CIRCUMCIRCLE_ARC_THREE_POINTS:
				g2.draw(new Arc2D.Double(4.5, 6.0, 15.0, 15.0, 20, 140, Arc2D.OPEN));
				openDot(g2, 5.0, 10.9, 2.0, ink);
				openDot(g2, 12.0, 6.0, 2.0, ink);
				openDot(g2, 19.0, 10.9, 2.0, ink);
				break;
			case EuclidianConstants.MODE_CIRCLE_SECTOR_THREE_POINTS:
				Arc2D.Double sector = new Arc2D.Double(4.5, 5.5, 15.0, 15.0, 20, 110, Arc2D.PIE);
				g2.setColor(softFill(ink));
				g2.fill(sector);
				g2.setColor(ink);
				g2.draw(sector);
				solidDot(g2, 12.0, 13.0, 2.0, ink);
				openDot(g2, 19.0, 10.4, 1.9, ink);
				openDot(g2, 7.2, 7.3, 1.9, ink);
				break;
			case EuclidianConstants.MODE_CIRCUMCIRCLE_SECTOR_THREE_POINTS:
				Arc2D.Double chord = new Arc2D.Double(4.5, 6.0, 15.0, 15.0, 15, 150, Arc2D.CHORD);
				g2.setColor(softFill(ink));
				g2.fill(chord);
				g2.setColor(ink);
				g2.draw(chord);
				openDot(g2, 4.8, 11.6, 1.9, ink);
				openDot(g2, 12.0, 6.0, 1.9, ink);
				openDot(g2, 19.2, 11.6, 1.9, ink);
				break;
			default:
				break;
		}
	}

	private static void drawConicGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_ELLIPSE_THREE_POINTS:
				g2.draw(new Ellipse2D.Double(4.0, 7.2, 16.0, 9.6));
				solidDot(g2, 7.2, 12.0, 1.8, ink);
				solidDot(g2, 16.8, 12.0, 1.8, ink);
				openDot(g2, 16.6, 8.1, 1.9, ink);
				break;
			case EuclidianConstants.MODE_HYPERBOLA_THREE_POINTS:
				g2.draw(new QuadCurve2D.Double(4.5, 5.0, 11.0, 12.0, 4.5, 19.0));
				g2.draw(new QuadCurve2D.Double(19.5, 5.0, 13.0, 12.0, 19.5, 19.0));
				solidDot(g2, 5.8, 12.0, 1.8, ink);
				solidDot(g2, 18.2, 12.0, 1.8, ink);
				break;
			case EuclidianConstants.MODE_PARABOLA:
				g2.draw(new QuadCurve2D.Double(5.0, 5.0, 12.0, 21.0, 19.0, 5.0));
				line(g2, 4.5, 18.5, 19.5, 18.5);
				solidDot(g2, 12.0, 9.5, 2.0, ink);
				break;
			case EuclidianConstants.MODE_CONIC_FIVE_POINTS:
				g2.draw(new Ellipse2D.Double(4.5, 6.8, 15.0, 10.4));
				openDot(g2, 7.2, 8.0, 1.7, ink);
				openDot(g2, 16.5, 8.0, 1.7, ink);
				openDot(g2, 4.8, 12.5, 1.7, ink);
				openDot(g2, 19.0, 13.5, 1.7, ink);
				openDot(g2, 12.0, 17.2, 1.7, ink);
				break;
			default:
				break;
		}
	}

	private static void drawMeasureGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_ANGLE:
			case EuclidianConstants.MODE_ANGLE_FIXED:
				line(g2, 5.5, 18.0, 19.5, 18.0);
				line(g2, 5.5, 18.0, 16.5, 6.0);
				g2.draw(new Arc2D.Double(1.0, 13.5, 9.5, 9.5, 0, 48, Arc2D.OPEN));
				openDot(g2, 5.5, 18.0, 1.9, ink);
				if (mode == EuclidianConstants.MODE_ANGLE_FIXED) {
					circle(g2, 15.2, 13.2, 1.6);
				}
				break;
			case EuclidianConstants.MODE_DISTANCE:
				line(g2, 5.0, 12.0, 19.0, 12.0);
				line(g2, 5.0, 8.0, 5.0, 16.0);
				line(g2, 19.0, 8.0, 19.0, 16.0);
				arrowHead(g2, 5.0, 12.0, 9.5, 12.0, 3.0);
				arrowHead(g2, 19.0, 12.0, 14.5, 12.0, 3.0);
				break;
			case EuclidianConstants.MODE_AREA:
				Path2D.Double tri = new Path2D.Double();
				tri.moveTo(5.0, 18.0);
				tri.lineTo(12.0, 5.5);
				tri.lineTo(19.0, 18.0);
				tri.closePath();
				g2.setColor(softFill(ink));
				g2.fill(tri);
				g2.setColor(ink);
				g2.draw(tri);
				Stroke prev = g2.getStroke();
				g2.setStroke(thinStroke());
				line(g2, 8.0, 18.0, 13.8, 10.5);
				line(g2, 12.0, 18.0, 16.0, 13.0);
				g2.setStroke(prev);
				break;
			case EuclidianConstants.MODE_SLOPE:
				line(g2, 4.5, 18.5, 19.5, 6.5);
				dashedLine(g2, 9.5, 14.5, 16.5, 14.5);
				dashedLine(g2, 16.5, 14.5, 16.5, 9.0);
				break;
			case EuclidianConstants.MODE_CREATE_LIST:
				centeredText(g2, "{ }", 12.0, 11.8, 12.5f, false);
				break;
			case EuclidianConstants.MODE_RELATION:
				centeredText(g2, "a=b", 12.0, 12.0, 8.5f, true);
				break;
			case EuclidianConstants.MODE_FUNCTION_INSPECTOR:
				g2.draw(new RoundRectangle2D.Double(4.5, 4.5, 15.0, 15.0, 2.5, 2.5));
				g2.draw(new QuadCurve2D.Double(6.0, 16.0, 12.0, 6.0, 18.0, 12.0));
				solidDot(g2, 12.0, 10.8, 2.0, ink);
				break;
			default:
				break;
		}
	}

	private static void drawTransformGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_MIRROR_AT_LINE:
				line(g2, 12.0, 4.2, 12.0, 19.8);
				openDot(g2, 6.2, 12.0, 2.3, ink);
				solidDot(g2, 17.8, 12.0, 2.3, ink);
				break;
			case EuclidianConstants.MODE_MIRROR_AT_POINT:
				dashedLine(g2, 6.2, 17.2, 17.8, 6.8);
				solidDot(g2, 12.0, 12.0, 2.3, ink);
				openDot(g2, 6.2, 17.2, 2.1, ink);
				openDot(g2, 17.8, 6.8, 2.1, ink);
				break;
			case EuclidianConstants.MODE_MIRROR_AT_CIRCLE:
				circle(g2, 10.5, 12.0, 5.8);
				dashedLine(g2, 10.5, 12.0, 19.0, 12.0);
				solidDot(g2, 12.8, 12.0, 1.9, ink);
				openDot(g2, 19.0, 12.0, 2.1, ink);
				break;
			case EuclidianConstants.MODE_ROTATE_BY_ANGLE:
				g2.draw(new Arc2D.Double(6.0, 5.0, 13.0, 13.0, -25, 125, Arc2D.OPEN));
				arrowHead(g2, 11.2, 5.1, 15.0, 5.8, 3.0);
				solidDot(g2, 11.5, 13.0, 2.1, ink);
				openDot(g2, 18.2, 15.2, 2.1, ink);
				openDot(g2, 9.8, 5.4, 2.1, ink);
				break;
			case EuclidianConstants.MODE_TRANSLATE_BY_VECTOR:
				openDot(g2, 5.8, 16.8, 2.2, ink);
				solidDot(g2, 17.8, 7.2, 2.2, ink);
				line(g2, 8.2, 14.9, 15.4, 9.1);
				arrowHead(g2, 15.6, 8.9, 11.5, 12.2, 3.2);
				break;
			case EuclidianConstants.MODE_DILATE_FROM_POINT:
				dashedLine(g2, 5.0, 19.0, 19.0, 5.0);
				dashedLine(g2, 5.0, 19.0, 19.5, 14.5);
				solidDot(g2, 5.0, 19.0, 2.1, ink);
				openDot(g2, 11.2, 12.8, 1.9, ink);
				openDot(g2, 17.5, 6.5, 2.4, ink);
				break;
			default:
				break;
		}
	}

	private static void drawInteractiveGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_SLIDER:
				line(g2, 4.5, 13.5, 19.5, 13.5);
				openDot(g2, 13.0, 13.5, 2.5, ink);
				centeredText(g2, "a = 2", 12.0, 7.0, 7.0f, true);
				break;
			case EuclidianConstants.MODE_TEXT:
				centeredText(g2, "T", 12.0, 12.2, 14.0f, true);
				break;
			case EuclidianConstants.MODE_IMAGE:
				g2.draw(new RoundRectangle2D.Double(4.5, 5.5, 15.0, 13.0, 2.2, 2.2));
				Path2D.Double mtn = new Path2D.Double();
				mtn.moveTo(5.8, 17.2);
				mtn.lineTo(10.0, 11.8);
				mtn.lineTo(13.2, 14.8);
				mtn.lineTo(15.8, 11.5);
				mtn.lineTo(18.5, 17.2);
				g2.draw(mtn);
				circle(g2, 15.0, 9.0, 1.3);
				break;
			case EuclidianConstants.MODE_BUTTON_ACTION:
				g2.draw(new RoundRectangle2D.Double(3.8, 7.2, 16.4, 9.6, 4.0, 4.0));
				centeredText(g2, "OK", 12.0, 12.1, 7.6f, true);
				break;
			case EuclidianConstants.MODE_SHOW_HIDE_CHECKBOX:
				g2.draw(new RoundRectangle2D.Double(5.0, 5.0, 14.0, 14.0, 3.0, 3.0));
				Path2D.Double chk = new Path2D.Double();
				chk.moveTo(8.2, 12.2);
				chk.lineTo(11.0, 15.0);
				chk.lineTo(16.2, 8.8);
				g2.draw(chk);
				break;
			case EuclidianConstants.MODE_TEXTFIELD_ACTION:
				g2.draw(new RoundRectangle2D.Double(3.8, 7.5, 16.4, 9.0, 2.8, 2.8));
				line(g2, 8.0, 10.0, 8.0, 14.0);
				break;
			default:
				break;
		}
	}

	private static void drawViewGroup(Graphics2D g2, Color ink, int mode) {
		switch (mode) {
			case EuclidianConstants.MODE_TRANSLATE_VIEW:
				line(g2, 12.0, 4.2, 12.0, 19.8);
				line(g2, 4.2, 12.0, 19.8, 12.0);
				arrowHead(g2, 12.0, 4.0, 12.0, 8.5, 2.8);
				arrowHead(g2, 12.0, 20.0, 12.0, 15.5, 2.8);
				arrowHead(g2, 4.0, 12.0, 8.5, 12.0, 2.8);
				arrowHead(g2, 20.0, 12.0, 15.5, 12.0, 2.8);
				break;
			case EuclidianConstants.MODE_ZOOM_IN:
			case EuclidianConstants.MODE_ZOOM_OUT:
				circle(g2, 10.5, 10.5, 5.6);
				line(g2, 14.6, 14.6, 19.2, 19.2);
				line(g2, 8.2, 10.5, 12.8, 10.5);
				if (mode == EuclidianConstants.MODE_ZOOM_IN) {
					line(g2, 10.5, 8.2, 10.5, 12.8);
				}
				break;
			case EuclidianConstants.MODE_SHOW_HIDE_OBJECT:
				solidDot(g2, 9.0, 14.5, 3.0, ink);
				Stroke prev = g2.getStroke();
				g2.setStroke(dashedStroke());
				circle(g2, 15.5, 8.8, 3.0);
				g2.setStroke(prev);
				break;
			case EuclidianConstants.MODE_SHOW_HIDE_LABEL:
				centeredText(g2, "Aa", 12.0, 12.2, 11.5f, false);
				break;
			case EuclidianConstants.MODE_COPY_VISUAL_STYLE:
				g2.draw(new RoundRectangle2D.Double(6.5, 4.5, 11.0, 5.0, 1.5, 1.5));
				Path2D.Double brush = new Path2D.Double();
				brush.moveTo(12.0, 9.5);
				brush.lineTo(12.0, 14.0);
				brush.lineTo(11.0, 19.0);
				brush.lineTo(13.0, 19.0);
				brush.lineTo(12.0, 14.0);
				g2.draw(brush);
				break;
			case EuclidianConstants.MODE_DELETE:
				Path2D.Double eraser = new Path2D.Double();
				eraser.moveTo(12.2, 5.0);
				eraser.lineTo(18.6, 11.4);
				eraser.lineTo(11.6, 18.4);
				eraser.lineTo(7.4, 18.4);
				eraser.lineTo(4.6, 15.6);
				eraser.lineTo(4.6, 12.6);
				eraser.closePath();
				g2.draw(eraser);
				line(g2, 8.2, 9.0, 14.6, 15.4);
				line(g2, 4.5, 18.6, 19.5, 18.6);
				break;
			default:
				break;
		}
	}
}
