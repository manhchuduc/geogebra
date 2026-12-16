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

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import org.geogebra.common.awt.GBasicStroke;
import org.geogebra.common.awt.GColor;
import org.geogebra.common.awt.GComposite;
import org.geogebra.common.awt.GPaint;
import org.geogebra.common.awt.GShape;
import org.geogebra.desktop.awt.GGraphics2DD;

/**
 * Wraps a cloned desktop {@link Graphics2D} so any GeoGebra {@code Previewable}
 * renders in olyGeo's dashed aesthetic matching the active tool or object color.
 */
final class OlyGeoPreviewGraphics2DD extends GGraphics2DD {

	static final BasicStroke PREVIEW_STROKE = new BasicStroke(
			1.55f,
			BasicStroke.CAP_ROUND,
			BasicStroke.JOIN_ROUND,
			10f,
			new float[] { 5f, 5f },
			0f);

	private static final Color FALLBACK_COLOR = new Color(0x1C, 0x1C, 0x1F);

	private final boolean lockBaseColor;
	private final int strokeAlpha;
	private final int fillAlpha;
	private Color strokeColor;
	private Color fillColor;

	OlyGeoPreviewGraphics2DD(Graphics2D clonedGraphics, Color baseColor, double opacity) {
		super(clonedGraphics);
		double clamped = Math.max(0.0, Math.min(1.0, opacity));
		this.lockBaseColor = baseColor != null;
		this.strokeAlpha = clampAlpha(Math.round(170.0 * clamped));
		this.fillAlpha = clampAlpha(Math.round(22.0 * clamped));
		Color initial = baseColor != null ? baseColor : FALLBACK_COLOR;
		updateRgb(initial.getRed(), initial.getGreen(), initial.getBlue());

		clonedGraphics.setRenderingHint(
				RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		clonedGraphics.setRenderingHint(
				RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		clonedGraphics.setRenderingHint(
				RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		clonedGraphics.setComposite(AlphaComposite.SrcOver);
		clonedGraphics.setStroke(PREVIEW_STROKE);
		clonedGraphics.setPaint(strokeColor);
	}

	private void updateRgb(int r, int g, int b) {
		this.strokeColor = new Color(r, g, b, strokeAlpha);
		this.fillColor = new Color(r, g, b, fillAlpha);
	}

	private static int clampAlpha(long alpha) {
		return (int) Math.max(0L, Math.min(255L, alpha));
	}

	private void applyStrokeStyle() {
		Graphics2D g2 = getNativeImplementation();
		g2.setComposite(AlphaComposite.SrcOver);
		g2.setStroke(PREVIEW_STROKE);
		g2.setPaint(strokeColor);
	}

	private void applyFillStyle() {
		Graphics2D g2 = getNativeImplementation();
		g2.setComposite(AlphaComposite.SrcOver);
		g2.setPaint(fillColor);
	}

	@Override
	public void setPaint(GPaint paint) {
		if (!lockBaseColor && paint instanceof GColor c) {
			updateRgb(c.getRed(), c.getGreen(), c.getBlue());
		}
	}

	@Override
	public void setColor(GColor selColor) {
		if (!lockBaseColor && selColor != null) {
			updateRgb(selColor.getRed(), selColor.getGreen(), selColor.getBlue());
		}
	}

	@Override
	public void setStroke(GBasicStroke s) {
		// Enforce consistent olyGeo dashed preview stroke.
	}

	@Override
	public void setComposite(GComposite comp) {
		// Keep preview alpha controlled by strokeColor / fillColor.
	}

	@Override
	public void draw(GShape shape) {
		applyStrokeStyle();
		super.draw(shape);
	}

	@Override
	public void fill(GShape shape) {
		applyFillStyle();
		super.fill(shape);
	}

	@Override
	public void drawLine(int x1, int y1, int x2, int y2) {
		applyStrokeStyle();
		super.drawLine(x1, y1, x2, y2);
	}

	@Override
	public void drawStraightLine(double x1, double y1, double x2, double y2) {
		applyStrokeStyle();
		super.drawStraightLine(x1, y1, x2, y2);
	}

	@Override
	public void drawRect(int x, int y, int width, int height) {
		applyStrokeStyle();
		super.drawRect(x, y, width, height);
	}

	@Override
	public void fillRect(int x, int y, int width, int height) {
		applyFillStyle();
		super.fillRect(x, y, width, height);
	}

	@Override
	public void drawRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
		applyStrokeStyle();
		super.drawRoundRect(x, y, width, height, arcWidth, arcHeight);
	}

	@Override
	public void fillRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
		applyFillStyle();
		super.fillRoundRect(x, y, width, height, arcWidth, arcHeight);
	}

	@Override
	public void drawString(String str, int x, int y) {
		applyStrokeStyle();
		super.drawString(str, x, y);
	}

	@Override
	public void drawString(String str, double x, double y) {
		applyStrokeStyle();
		super.drawString(str, x, y);
	}
}
