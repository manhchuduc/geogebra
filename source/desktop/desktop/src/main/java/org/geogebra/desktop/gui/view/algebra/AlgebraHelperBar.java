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

import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JLabel;
import javax.swing.JPopupMenu;
import javax.swing.JToolBar;

import org.geogebra.common.gui.view.algebra.AlgebraView.SortMode;
import org.geogebra.common.main.settings.AlgebraStyle;
import org.geogebra.desktop.gui.theme.OlyGeoIconsD;
import org.geogebra.desktop.gui.theme.OlyGeoThemeD;
import org.geogebra.desktop.gui.util.PopupMenuButtonD;
import org.geogebra.desktop.main.AppD;
import org.geogebra.desktop.main.LocalizationD;

/**
 * Helper tool bar for the algebra view which displays some useful buttons to
 * change the functionality (e.g. show auxiliary objects).
 */
public class AlgebraHelperBar extends JToolBar implements ActionListener {
	/** */
	private static final long serialVersionUID = 1L;

	/**
	 * The algebra view which uses this tool bar.
	 */
	protected AlgebraViewD algebraView;

	/**
	 * Instance of the application.
	 */
	protected AppD app;

	private final LocalizationD loc;
	private final List<AlgebraStyle> algebraStyles;

	/**
	 * Button to show/hide auxiliary objects in the algebra view.
	 */
	private JButton toggleAuxiliary;

	/**
	 * Button to toggle between the two tree modes of the algebra view: -
	 * Categorize objects by free / independent / auxiliary - Categorize objects
	 * by their type
	 */
	protected PopupMenuButtonD toggleTypeTreeMode;

	protected PopupMenuButtonD toggleDescriptionMode;

	private JPopupMenu treeModeMenu;
	private JPopupMenu descriptionMenu;

	/**
	 * Helper bar.
	 *
	 * @param algebraView algebra view
	 * @param app application
	 */
	public AlgebraHelperBar(AlgebraViewD algebraView, AppD app) {
		this.algebraView = algebraView;
		this.app = app;
		this.loc = app.getLocalization();
		this.algebraStyles = AlgebraStyle.getAvailableValues(app);
		setFloatable(false);
		setBackground(OlyGeoThemeD.SURFACE_RAIL);
		setBorder(BorderFactory.createEmptyBorder());

		addButtons();

		updateStates();
		updateLabels();
	}

	/**
	 * add the buttons
	 */
	protected void addButtons() {
		double ratio = app.getImageManager().getPixelRatio();
		int iconSize = 16;

		toggleAuxiliary = new JButton(
				OlyGeoIconsD.createUiIcon(
						OlyGeoIconsD.UiIcon.AUXILIARY, iconSize, ratio, OlyGeoThemeD.INK_PRIMARY)) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				OlyGeoThemeD.paintCardButtonBackground(g, this, isSelected(), false, 7);
				super.paintComponent(g);
			}

			@Override
			public Dimension getPreferredSize() {
				return new Dimension(30, 28);
			}
		};
		toggleAuxiliary.setSelectedIcon(
				OlyGeoIconsD.createUiIcon(
						OlyGeoIconsD.UiIcon.AUXILIARY, iconSize, ratio, OlyGeoThemeD.ACCENT));
		toggleAuxiliary.setOpaque(false);
		toggleAuxiliary.setContentAreaFilled(false);
		toggleAuxiliary.setBorderPainted(false);
		toggleAuxiliary.setFocusPainted(false);
		toggleAuxiliary.setRolloverEnabled(true);
		toggleAuxiliary.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		toggleAuxiliary.setBorder(BorderFactory.createEmptyBorder(4, 7, 4, 7));
		toggleAuxiliary.addActionListener(this);
		add(toggleAuxiliary);

		addSeparator();

		toggleTypeTreeMode = new PopupMenuButtonD(app);
		buildTreeModeMenu();
		toggleTypeTreeMode.setPopupMenu(treeModeMenu);
		toggleTypeTreeMode.setKeepVisible(true);
		toggleTypeTreeMode.setStandardButton(true);
		toggleTypeTreeMode.setIcon(
				OlyGeoIconsD.createUiIcon(
						OlyGeoIconsD.UiIcon.SORT, iconSize, ratio, OlyGeoThemeD.INK_PRIMARY));
		add(toggleTypeTreeMode);

		toggleDescriptionMode = new PopupMenuButtonD(app);
		buildDescriptionMenu();
		toggleDescriptionMode.setPopupMenu(descriptionMenu);
		toggleDescriptionMode.setKeepVisible(true);
		toggleDescriptionMode.setStandardButton(true);
		toggleDescriptionMode.setIcon(
				OlyGeoIconsD.createUiIcon(
						OlyGeoIconsD.UiIcon.FORMULA, iconSize, ratio, OlyGeoThemeD.INK_PRIMARY));
		add(toggleDescriptionMode);
	}

	/**
	 * Update the UI
	 */
	public void update() {
		removeAll();
		addButtons();
		updateLabels();
	}

	private void updateStates() {
		toggleAuxiliary.setSelected(app.showAuxiliaryObjects());
	}

	/**
	 * Update the tool tip texts (used for language change).
	 */
	public void updateLabels() {
		toggleAuxiliary.setToolTipText(loc.getPlainTooltip("AuxiliaryObjects"));

		toggleTypeTreeMode.setToolTipText(loc.getPlainTooltip("SortObjectsBy"));
		buildTreeModeMenu();
		buildDescriptionMenu();
	}

	/**
	 * React to button presses.
	 */
	@Override
	public void actionPerformed(ActionEvent e) {
		if (e.getSource() == toggleAuxiliary) {
			app.setShowAuxiliaryObjects(!app.showAuxiliaryObjects());
			toggleAuxiliary.setSelected(app.showAuxiliaryObjects());
		}
	}

	void buildTreeModeMenu() {
		if (treeModeMenu == null) {
			treeModeMenu = new JPopupMenu();
		}
		treeModeMenu.removeAll();
		treeModeMenu.setBackground(OlyGeoThemeD.SURFACE_WHITE);
		treeModeMenu.setBorder(OlyGeoThemeD.createPopupBorder());

		JLabel title = new JLabel(loc.getMenu("SortBy") + ":");
		title.setFont(OlyGeoThemeD.deriveUiFont(app.getBoldFont(), false));
		title.setForeground(OlyGeoThemeD.INK_PRIMARY);
		title.setIcon(app.getEmptyIcon());
		title.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
		treeModeMenu.add(title);

		SortMode[] sortModes =
				new SortMode[] {SortMode.DEPENDENCY, SortMode.TYPE, SortMode.LAYER, SortMode.ORDER};

		for (int i = 0; i < sortModes.length; i++) {
			JCheckBoxMenuItem mi = new JCheckBoxMenuItem();
			mi.setFont(OlyGeoThemeD.deriveUiFont(app.getPlainFont(), false));
			mi.setBackground(OlyGeoThemeD.SURFACE_WHITE);
			mi.setForeground(OlyGeoThemeD.INK_TEXT);
			final SortMode sort = sortModes[i];
			mi.setText(loc.getMenu(sort.toString()));

			mi.addActionListener(e -> {
				app.getSettings().getAlgebra().setTreeMode(sort);
				buildTreeModeMenu();
			});
			mi.setSelected(algebraView.getTreeMode() == sortModes[i]);
			treeModeMenu.add(mi);
		}

		app.setComponentOrientation(treeModeMenu);
	}

	void buildDescriptionMenu() {
		if (descriptionMenu == null) {
			descriptionMenu = new JPopupMenu();
		}
		descriptionMenu.removeAll();
		descriptionMenu.setBackground(OlyGeoThemeD.SURFACE_WHITE);
		descriptionMenu.setBorder(OlyGeoThemeD.createPopupBorder());

		JLabel title = new JLabel(loc.getMenu("AlgebraDescriptions") + ":");
		title.setFont(OlyGeoThemeD.deriveUiFont(app.getBoldFont(), false));
		title.setForeground(OlyGeoThemeD.INK_PRIMARY);
		title.setIcon(app.getEmptyIcon());
		title.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
		descriptionMenu.add(title);

		algebraStyles.forEach(style -> {
			JCheckBoxMenuItem mi = new JCheckBoxMenuItem();
			mi.setFont(OlyGeoThemeD.deriveUiFont(app.getPlainFont(), false));
			mi.setBackground(OlyGeoThemeD.SURFACE_WHITE);
			mi.setForeground(OlyGeoThemeD.INK_TEXT);
			mi.setText(loc.getMenu(style.getTranslationKey()));
			mi.addActionListener(e -> {
				app.getSettings().getAlgebra().setStyle(style);
				app.getKernel().updateConstruction(false);
				buildDescriptionMenu();
			});
			mi.setSelected(algebraView.getTreeMode() == SortMode.DEPENDENCY);
			descriptionMenu.add(mi);
		});

		app.setComponentOrientation(treeModeMenu);
	}
}
