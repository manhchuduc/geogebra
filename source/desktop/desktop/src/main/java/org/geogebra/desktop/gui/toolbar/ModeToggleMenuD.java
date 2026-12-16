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

package org.geogebra.desktop.gui.toolbar;

import java.awt.Color;
import java.awt.Component;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.kernel.ModeSetter;
import org.geogebra.desktop.gui.theme.OlyGeoThemeD;
import org.geogebra.desktop.main.AppD;

/**
 * JToggle button combined with popup menu for mode selection
 */
public class ModeToggleMenuD extends JPanel {

	private static final long serialVersionUID = 1L;
	ModeToggleButtonGroup bg;
	private final ToolToggleButton tbutton;
	private ToolToggleButton mouseOverButton;
	private final JPopupMenu popMenu;
	private ArrayList<JMenuItem> menuItemList;

	private ActionListener popupMenuItemListener;
	private AppD app;
	int size;
	private Timer hidePopupTimer;
	private final MouseAdapter popupMouseListener = new MouseAdapter() {
		@Override
		public void mouseEntered(MouseEvent e) {
			cancelPopupHide();
		}

		@Override
		public void mouseExited(MouseEvent e) {
			schedulePopupHide();
		}
	};

	private final ToolbarD toolbar;

	static final Color bgColor = OlyGeoThemeD.SURFACE_WHITE;

	/**
	 * @param app application
	 * @param toolbar toolbar
	 * @param bg button group
	 */
	public ModeToggleMenuD(AppD app, ToolbarD toolbar, ModeToggleButtonGroup bg) {
		this.app = app;
		this.bg = bg;
		setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
		setOpaque(false);
		this.toolbar = toolbar;

		tbutton = new ToolToggleButton(this, toolbar, app);
		tbutton.setAlignmentY(BOTTOM_ALIGNMENT);
		add(tbutton);

		popMenu = new JPopupMenu();
		popMenu.setBackground(bgColor);
		popMenu.setBorder(OlyGeoThemeD.createPopupBorder());
		popMenu.addMouseListener(popupMouseListener);
		menuItemList = new ArrayList<>();
		popupMenuItemListener = new MenuItemListener();
		size = 0;
	}

	public int getToolsCount() {
		return size;
	}

	public JToggleButton getJToggleButton() {
		return tbutton;
	}

	/**
	 * @param mode mode
	 * @return success
	 */
	public boolean selectMode(int mode) {
		String modeText = mode + "";
		for (int i = 0; i < size; i++) {
			JMenuItem mi = menuItemList.get(i);
			// found item for mode?
			if (mi.getActionCommand().equals(modeText)) {
				selectItem(mi, ModeSetter.DOCK_PANEL);
				return true;
			}
		}
		return false;
	}

	/**
	 * @return first mode
	 */
	public int getFirstMode() {
		if (menuItemList == null || menuItemList.size() == 0) {
			return -1;
		}
		JMenuItem mi = menuItemList.get(0);
		return Integer.parseInt(mi.getActionCommand());
	}

	private void selectItem(JMenuItem mi, ModeSetter ms) {
		// check if the menu item is already selected
		boolean imageDialog =
				mi.getActionCommand().equals(Integer.toString(EuclidianConstants.MODE_IMAGE));
		if (tbutton.isSelected()
				&& tbutton.getActionCommand().equals(mi.getActionCommand())
				&& !imageDialog) {
			return;
		}

		int modeId = Integer.parseInt(mi.getActionCommand());
		int barSize = app.getToolbarVectorIconSize();
		tbutton.setIcon(app.getModeIcon(modeId, OlyGeoThemeD.INK_PRIMARY, barSize));
		tbutton.setSelectedIcon(app.getModeIcon(modeId, OlyGeoThemeD.ACCENT, barSize));
		tbutton.setToolTipText(app.getToolTooltipHTML(modeId));
		tbutton.setActionCommand(mi.getActionCommand());
		tbutton.setSelected(true);
		if (imageDialog && ms == ModeSetter.TOOLBAR) {
			tbutton.doClick();
		}
		// tbutton.requestFocus();
	}

	/**
	 * @param mode mode to add
	 */
	public void addMode(int mode) {
		// add menu item to popup menu
		JMenuItem mi = new JMenuItem();
		mi.setFont(OlyGeoThemeD.deriveUiFont(app.getPlainFont(), false));
		mi.setBackground(bgColor);
		mi.setForeground(OlyGeoThemeD.INK_TEXT);
		mi.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 14));
		mi.setIconTextGap(10);

		// tool name as text
		mi.setText(app.getToolName(mode));

		Icon popupIcon = app.getModeIcon(mode, OlyGeoThemeD.INK_PRIMARY, 20);
		String actionText = Integer.toString(mode);
		mi.setIcon(popupIcon);
		mi.setActionCommand(actionText);
		mi.addActionListener(popupMenuItemListener);
		mi.addMouseListener(popupMouseListener);

		popMenu.add(mi);
		menuItemList.add(mi);
		size++;

		if (size == 1) {
			// init tbutton with full toolbar icon + selected burgundy icon
			int barSize = app.getToolbarVectorIconSize();
			tbutton.setIcon(app.getModeIcon(mode, OlyGeoThemeD.INK_PRIMARY, barSize));
			tbutton.setSelectedIcon(app.getModeIcon(mode, OlyGeoThemeD.ACCENT, barSize));
			tbutton.setActionCommand(actionText);

			// tooltip: tool name and tool help
			tbutton.setToolTipText(app.getToolTooltipHTML(mode));

			// add button to button group
			bg.add(tbutton);
		}

		app.setComponentOrientation(mi);
	}

	/**
	 * Removes all modes from the toggle menu. Used for the temporary
	 * perspective.
	 *
	 * @author Florian Sonner
	 * @version 2008-10-22
	 */
	public void clearModes() {
		popMenu.removeAll();
		menuItemList.clear();
		size = 0;
	}

	/**
	 * Add a separator.
	 */
	public void addSeparator() {
		popMenu.addSeparator();
		popMenu.getComponent(popMenu.getComponentCount() - 1).addMouseListener(popupMouseListener);
	}

	// sets new mode when item in popup menu is selected
	private final class MenuItemListener implements ActionListener {

		@Override
		public void actionPerformed(ActionEvent e) {
			JMenuItem item = (JMenuItem) e.getSource();
			if (!Integer.toString(EuclidianConstants.MODE_IMAGE).equals(item.getActionCommand())) {
				selectItem(item, ModeSetter.TOOLBAR);
				tbutton.doClick();
			} else {
				tbutton.setSelected(false);
				tbutton.getModel().setRollover(false);
				tbutton.repaint();
				String oldCmd = tbutton.getActionCommand();
				tbutton.setActionCommand(item.getActionCommand());
				tbutton.doClick();
				tbutton.setActionCommand(oldCmd);
			}
		}
	}

	/**
	 * @param bt button
	 */
	public void setMouseOverButton(ToolToggleButton bt) {
		mouseOverButton = bt;
		repaint();
	}

	public JToggleButton getMouseOverButton() {
		return mouseOverButton;
	}

	/**
	 * Show active popup
	 */
	public void mouseOver() {
		// popup menu is showing
		JPopupMenu activeMenu = bg.getActivePopupMenu();
		if (activeMenu != null && activeMenu.isShowing()) {
			setPopupVisible(true);
		}
	}

	/**
	 * shows / hides popup menu
	 * @param flag whether to show
	 */
	public void setPopupVisible(boolean flag) {
		if (flag) {
			cancelPopupHide();
			bg.setActivePopupMenu(popMenu);
			if (popMenu.isShowing()) {
				return;
			}
			Point locButton = tbutton.getLocationOnScreen();
			Component component = SwingUtilities.getRootPane(tbutton);
			if (component == null) {
				component = app.getMainComponent(); // if geogebrapanel is
			}
			// inside an awt window
			Point locApp = component.getLocationOnScreen();

			if (toolbar.getOrientation() == SwingConstants.HORIZONTAL) {
				tbutton.repaint();

				int offsetx = 0;
				if (app.getLocalization().isRightToLeftReadingOrder()) {
					// needed otherwise popMenu.getWidth() can return 0
					popMenu.setVisible(true);
					offsetx = popMenu.getWidth() - tbutton.getWidth();
				}

				popMenu.show(
						component,
						locButton.x - locApp.x - offsetx,
						locButton.y - locApp.y + tbutton.getHeight());
			} else {
				popMenu.show(
						component,
						locButton.x - locApp.x + tbutton.getWidth(),
						locButton.y - locApp.y + tbutton.getHeight() / 2);
			}
		} else {
			cancelPopupHide();
			popMenu.setVisible(false);
		}

		tbutton.repaint();
	}

	void schedulePopupHide() {
		if (!popMenu.isShowing()) {
			return;
		}
		if (hidePopupTimer == null) {
			hidePopupTimer = new Timer(250, e -> setPopupVisible(false));
			hidePopupTimer.setRepeats(false);
		}
		hidePopupTimer.restart();
	}

	void cancelPopupHide() {
		if (hidePopupTimer != null) {
			hidePopupTimer.stop();
		}
	}

	/**
	 * @return whether the popup menu is currently showing
	 */
	public boolean isPopupShowing() {
		return popMenu.isShowing();
	}
}
