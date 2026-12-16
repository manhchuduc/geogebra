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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Rectangle;

import javax.swing.JPanel;

import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.kernel.commands.AlgebraTest;
import org.geogebra.desktop.main.AppD;
import org.geogebra.desktop.main.LocalizationD;
import org.junit.jupiter.api.Test;

class OlyGeoCanvasHudDTest {

	@Test
	void hudLayoutAndButtonActionsWorkCorrectly() {
		AlgebraTest.createApp();

		AppD app = mock(AppD.class);
		LocalizationD loc = mock(LocalizationD.class);
		when(app.getLocalization()).thenReturn(loc);
		when(loc.getMenu("Move")).thenReturn("Move");
		when(loc.getMenu("ZoomIn")).thenReturn("Zoom In");
		when(loc.getMenu("ZoomOut")).thenReturn("Zoom Out");
		when(loc.getMenu("StandardView")).thenReturn("Standard View");

		EuclidianView view = mock(EuclidianView.class);
		JPanel canvas = new JPanel();

		OlyGeoCanvasHudD hud = new OlyGeoCanvasHudD(app, view, canvas);
		assertFalse(hud.isOptimizedDrawingEnabled());

		hud.setBounds(0, 0, 800, 600);
		hud.doLayout();

		assertEquals(new Rectangle(0, 0, 800, 600), canvas.getBounds());
		assertTrue(hud.getQuickMoveButton().isVisible());
		assertEquals(new Rectangle(16, 538, 44, 44), hud.getQuickMoveButton().getBounds());
		assertEquals(
				new Rectangle(740, 458, 42, 124),
				hud.getZoomInButton().getParent().getBounds());

		hud.getQuickMoveButton().doClick();
		verify(app).setMoveMode();

		hud.getZoomInButton().doClick();
		verify(view).zoomAroundCenter(1.25);

		hud.getZoomOutButton().doClick();
		verify(view).zoomAroundCenter(1.0 / 1.25);

		hud.getResetViewButton().doClick();
		verify(view).setStandardView(true);
	}
}
