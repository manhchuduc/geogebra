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

package org.geogebra.desktop.gui.view.algebra;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;

import org.geogebra.common.gui.view.algebra.AlgebraView.SortMode;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.main.settings.AlgebraStyle;
import org.geogebra.desktop.awt.GColorD;
import org.geogebra.desktop.gui.theme.OlyGeoThemeD;
import org.geogebra.desktop.main.AppD;
import org.geogebra.desktop.main.ScaledIcon;
import org.geogebra.desktop.util.GuiResourcesD;

/**
 * Algebra view cell renderer
 *
 * @author Markus
 */
public class AlgebraTreeCellRenderer extends DefaultTreeCellRenderer {

	private static final long serialVersionUID = 1L;
	private static final int SWATCH_ICON_SIZE = 16;

	protected AppD app;
	protected final AlgebraTree view;
	protected Kernel kernel;
	private ScaledIcon iconShown;
	private ScaledIcon iconHidden;
	private final Map<Integer, ScaledIcon> swatchCache = new HashMap<>();

	private ScaledIcon latexIcon;

	/**
	 * @param app application
	 * @param view AV
	 */
	public AlgebraTreeCellRenderer(AppD app, AlgebraTree view) {
		setOpaque(true);
		setBackgroundSelectionColor(OlyGeoThemeD.SURFACE_SELECTION);
		setBackgroundNonSelectionColor(OlyGeoThemeD.SURFACE_PAPER);
		this.app = app;
		this.kernel = app.getKernel();
		update();
		this.view = view;

		this.setIconTextGap(10);
	}

	/**
	 * Update icons
	 */
	public void update() {
		swatchCache.clear();
		double ratio = Math.max(1.0, app.getImageManager().getPixelRatio());
		iconShown = createSwatchIcon(OlyGeoThemeD.INK_PRIMARY, true, ratio);
		iconHidden = createSwatchIcon(new Color(0x9A, 0x9A, 0x9A), false, ratio);

		setOpenIcon(app.getScaledIcon(GuiResourcesD.TREE_OPENED));
		setClosedIcon(app.getScaledIcon(GuiResourcesD.TREE_CLOSED));

		latexIcon = new ScaledIcon(this);
	}

	private ScaledIcon getSwatchIcon(GeoElement geo) {
		Color color = GColorD.getAwtColor(geo.getAlgebraColor());
		boolean visible = geo.isEuclidianVisible();
		int key = (visible ? 1 : 0) | (color.getRGB() << 1);
		ScaledIcon cached = swatchCache.get(key);
		if (cached == null) {
			double ratio = Math.max(1.0, app.getImageManager().getPixelRatio());
			cached = createSwatchIcon(visible ? color : new Color(0x9A, 0x9A, 0x9A), visible, ratio);
			swatchCache.put(key, cached);
		}
		return cached;
	}

	private static ScaledIcon createSwatchIcon(Color color, boolean filled, double ratio) {
		int pxSize = (int) Math.round(SWATCH_ICON_SIZE * ratio);
		BufferedImage image = new BufferedImage(pxSize, pxSize, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g2 = image.createGraphics();
		try {
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(
					RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g2.scale(ratio, ratio);

			double d = 10.0;
			double offset = (SWATCH_ICON_SIZE - d) / 2.0;
			Ellipse2D.Double circle = new Ellipse2D.Double(offset, offset, d, d);
			if (filled) {
				g2.setColor(color);
				g2.fill(circle);
				g2.setColor(new Color(0, 0, 0, 45));
				g2.setStroke(new BasicStroke(1f));
				g2.draw(circle);
			} else {
				g2.setColor(OlyGeoThemeD.SURFACE_PAPER);
				g2.fill(circle);
				g2.setColor(color);
				g2.setStroke(new BasicStroke(1.5f));
				g2.draw(circle);
			}
		} finally {
			g2.dispose();
		}
		return new ScaledIcon(image, ratio);
	}

	/**
	 * @param geo
	 *            geo
	 * @param node tree node
	 * @return description of the geo
	 */
	protected String getDescription(GeoElement geo, GeoMutableTreeNode node) {
		return geo.getLabelTextOrHTML();
	}

	@Override
	public Component getTreeCellRendererComponent(
			JTree tree,
			Object value,
			boolean itemSelected,
			boolean expanded,
			boolean leaf,
			int row,
			boolean itemHasFocus) {

		if (value instanceof GeoMutableTreeNode) {
			GeoElement geo = ((GeoMutableTreeNode) value).getGeo();
			setForeground(GColorD.getAwtColor(geo.getAlgebraColor()));

			String text = getDescription(geo, (GeoMutableTreeNode) value);

			// make sure we use a font that can display the text
			setFont(app.getFontCanDisplayAwt(text, Font.BOLD));
			setText(text);

			if (geo.doHighlighting()) {
				setBackground(OlyGeoThemeD.SURFACE_SELECTION);
			} else {
				setBackground(getBackgroundNonSelectionColor());
			}

			setIcon(getSwatchIcon(geo));

			// if enabled, render with LaTeX
			AlgebraStyle algebraStyle = app.getAlgebraStyle();
			if (view.isRenderLaTeX()
					&& algebraStyle == AlgebraStyle.VALUE
					&& geo.isDefined()
					&& geo.isLaTeXDrawableGeo()) {
				Font latexFont = new Font(
						app.getBoldFont().getName(), app.getBoldFont().getStyle(), app.getFontSize() - 1);
				String latexStr = geo.getLaTeXAlgebraDescription(true, StringTemplate.latexTemplate);
				if (latexStr != null) {
					latexStr = "\\;" + latexStr; // add a little space for the icon
					app.getDrawEquation()
							.drawLatexImageIcon(
									app,
									latexIcon,
									latexStr,
									latexFont,
									false,
									getForeground(),
									this.getBackground());
					setIcon(ScaledIcon.joinIcons((ScaledIcon) getIcon(), latexIcon, this));
					setText(" ");
				}
			}

			setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 8));
		} else { // no GeoElement
			DefaultMutableTreeNode node = (DefaultMutableTreeNode) value;
			// has children, display icon to expand / collapse the node
			if (!node.isLeaf()) {
				if (expanded) {
					setIcon(getOpenIcon());
				} else {
					setIcon(getClosedIcon());
				}

				setBorder(BorderFactory.createEmptyBorder(5, 4, 5, 8));
			}

			// no children, display no icon
			else {
				// align all elements, therefore add the space the icon would
				// normally take as a padding
				setBorder(BorderFactory.createEmptyBorder(
						5, getOpenIcon().getIconWidth() + getIconTextGap() + 4, 5, 8));
				setIcon(null);
			}

			setForeground(OlyGeoThemeD.INK_PRIMARY);
			setBackground(getBackgroundNonSelectionColor());

			String str = (view.getTreeMode() == SortMode.LAYER)
					? app.getLocalization().getPlain("LayerA", value.toString())
					: value.toString();

			setText(str);

			// make sure we use a font that can display the text
			setFont(app.getFontCanDisplayAwt(str));
		}
		return this;
	}

	public ScaledIcon getIconShown() {
		return iconShown;
	}

	public ScaledIcon getIconHidden() {
		return iconHidden;
	}
} // MyRenderer
