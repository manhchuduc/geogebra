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

package org.geogebra.desktop.gui.layout;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import org.geogebra.common.gui.SetLabels;
import org.geogebra.desktop.gui.theme.OlyGeoIconsD;
import org.geogebra.desktop.gui.theme.OlyGeoThemeD;
import org.geogebra.desktop.main.AppD;
import org.geogebra.desktop.main.DockBarInterface;

/**
 * Toolbar to hold launching buttons for minimized views.
 *
 * @author G. Sturr
 *
 */
public class DockBar extends JPanel implements SetLabels, DockBarInterface {

	private static final long serialVersionUID = 1L;

	private AppD app;

	private PerspectivePanel popup;
	private JPanel slimSidebarPanel;
	private JLabel lblIcon;

	private boolean isEastOrientation = true;
	private boolean showButtonBar = false;
	private boolean sideBarHasMouse = false;

	/**
	 * Constructor
	 *
	 * @param app application
	 */
	public DockBar(AppD app) {

		this.app = app;
		setBorder(BorderFactory.createEmptyBorder());
		initGUI();
	}

	// ==============================
	// GUI
	// ==============================

	private void initGUI() {

		// buildButtonPanel();
		buildSlimSidebarPanel();
		slimSidebarPanel.setBorder(OlyGeoThemeD.createSubtleLineBorder(0, 1, 0, 0));

		registerListeners();
		setLayout(new BorderLayout());
		updateLayout();
	}

	private void registerListeners() {
		SidebarMouseListener l = new SidebarMouseListener();
		slimSidebarPanel.addMouseListener(l);
	}

	/**
	 *
	 * @return a new perspective panel
	 */
	PerspectivePanel newPerspectivePanel() {
		return new PerspectivePanel(app, this);
	}

	/**
	 * Creates sidebarButtonPanel, a slim vertical bar that acts a button to
	 * open the perspective popup.
	 *
	 */
	private JPanel buildSlimSidebarPanel() {

		if (slimSidebarPanel == null) {
			slimSidebarPanel = new JPanel(new BorderLayout(0, 0));
			slimSidebarPanel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

			lblIcon = new JLabel(
					OlyGeoIconsD.createUiIcon(
							OlyGeoIconsD.UiIcon.CHEVRON_LEFT,
							12,
							app.getImageManager().getPixelRatio(),
							OlyGeoThemeD.INK_MUTED),
					SwingConstants.CENTER);
			lblIcon.setPreferredSize(new Dimension(18, 0));

			slimSidebarPanel.add(lblIcon, BorderLayout.CENTER);

			slimSidebarPanel.setBackground(OlyGeoThemeD.SURFACE_RAIL);
		}

		return slimSidebarPanel;
	}

	/**
	 * set sidebar triangle orientation
	 *
	 * @param popupIsVisible
	 *            right if true, left if false
	 */
	public void setSidebarTriangle(boolean popupIsVisible) {
		OlyGeoIconsD.UiIcon iconKind = (popupIsVisible ^ !isEastOrientation())
				? OlyGeoIconsD.UiIcon.CHEVRON_RIGHT
				: OlyGeoIconsD.UiIcon.CHEVRON_LEFT;
		lblIcon.setIcon(OlyGeoIconsD.createUiIcon(
				iconKind, 12, app.getImageManager().getPixelRatio(), OlyGeoThemeD.INK_MUTED));

		slimSidebarPanel.repaint();
	}

	// ==============================
	// Event Handlers
	// ==============================

	/**
	 * Updates the layout to display either (1) a minimized panel that acts as a
	 * button (slimSidebarPanel) or (2) a panel with buttons to hide/show views
	 * (buttonPanel)
	 */
	protected void updateLayout() {

		removeAll();

		if (!showButtonBar) {
			add(slimSidebarPanel, BorderLayout.CENTER);
		}
		revalidate();
	}

	@Override
	public void showPopup() {

		popup = newPerspectivePanel();
		int horizontal;
		if (isEastOrientation()) {
			horizontal = -popup.getPreferredSize().width;
		} else {
			horizontal = slimSidebarPanel.getPreferredSize().width;
		}

		int y = (slimSidebarPanel.getHeight() - popup.getPreferredSize().height) / 2;

		popup.show(this, horizontal, y);

		if (!popup.isVisible()) {
			// has mouse
			popup.superSetVisible(true);
		}
	}

	@Override
	public void hidePopup() {
		if (popup != null && popup.isVisible()) {
			popup.superSetVisible(false);
		}
	}

	void togglePopup() {
		if (popup == null || !popup.isVisible()) {
			showPopup();
		} else {
			popup.superSetVisible(false);
		}
	}

	@Override
	public void setLabels() {

		// btnProperties.setToolTipText(app.getMenu("Layout"));
		// btnKeyboard.setToolTipText(app.getPlain("Keyboard"));

		// btnPrint.setToolTipText(app.getMenu("Print"));
		// btnFileSave.setToolTipText(app.getMenu("Save"));
		// btnFileOpen.setToolTipText(app.getMenu("Load"));

		// updateViewButtons();

	}

	void setSideBarHasMouse(boolean flag) {
		sideBarHasMouse = flag;
	}

	/**
	 *
	 * @return true if side bar has mouse
	 */
	public boolean sideBarHasMouse() {
		return sideBarHasMouse;
	}

	// ==============================
	// Listeners
	// ==============================

	/**
	 * Mouse listener to handle mouse events for the sidebar.
	 */
	public class SidebarMouseListener extends MouseAdapter {
		@Override
		public void mouseClicked(MouseEvent e) {
			if (e.getClickCount() > 0) {
				togglePopup();
			}
		}

		@Override
		public void mouseEntered(MouseEvent e) {
			if (e.getSource() == slimSidebarPanel) {
				slimSidebarPanel.setBackground(OlyGeoThemeD.SURFACE_HOVER);
				setSideBarHasMouse(true);
			}
		}

		@Override
		public void mouseExited(MouseEvent e) {
			if (e.getSource() == slimSidebarPanel) {
				slimSidebarPanel.setBackground(OlyGeoThemeD.SURFACE_SUBTLE);
				setSideBarHasMouse(false);
			}
		}
	}

	// ==============================
	// Getters/Setters
	// ==============================

	@Override
	public boolean isShowButtonBar() {
		return showButtonBar;
	}

	@Override
	public void setShowButtonBar(boolean showButtonBar) {
		this.showButtonBar = showButtonBar;
		updateLayout();
	}

	@Override
	public boolean isEastOrientation() {
		return isEastOrientation;
	}

	@Override
	public void setEastOrientation(boolean eastOrientation) {
		this.isEastOrientation = eastOrientation;
		setSidebarTriangle(popup != null && popup.isVisible());
	}
}
