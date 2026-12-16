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

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.Collections;
import java.util.List;

import javax.swing.ToolTipManager;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.euclidian.EuclidianController;
import org.geogebra.common.euclidian.MoveMode;
import org.geogebra.common.euclidian.event.AbstractEvent;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.geos.GeoCurveCartesian;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoPolyLine;
import org.geogebra.common.kernel.geos.GeoPolygon;
import org.geogebra.common.kernel.kernelND.GeoConicND;
import org.geogebra.common.kernel.kernelND.GeoLineND;
import org.geogebra.common.kernel.kernelND.GeoPointND;
import org.geogebra.common.kernel.kernelND.GeoSegmentND;
import org.geogebra.desktop.euclidian.event.MouseEventD;
import org.geogebra.desktop.main.AppD;

/**
 * EuclidianController.java
 *
 * Created on 16. October 2001, 15:41
 */
public class EuclidianControllerD extends EuclidianController
		implements EuclidianControllerListeners {

	private int moveCounter = 0;
	private int defaultInitialDelay;
	private boolean olyGeoPointerDown;
	private boolean olyGeoDragging;
	private int olyGeoPressX;
	private int olyGeoPressY;
	private int olyGeoDragX;
	private int olyGeoDragY;

	/***********************************************
	 * Creates new EuclidianController
	 *
	 * @param kernel
	 *            kernel
	 **********************************************/
	public EuclidianControllerD(Kernel kernel) {
		super(kernel.getApplication());
		setKernel(kernel);

		// for tooltip manager
		defaultInitialDelay = ToolTipManager.sharedInstance().getInitialDelay();
	}

	@Override
	public AppD getApplication() {
		return (AppD) app;
	}

	boolean isOlyGeoDragging() {
		return olyGeoDragging
				|| (olyGeoPointerDown && moveMode != MoveMode.NONE)
				|| isDragging();
	}

	boolean isOlyGeoViewPanning() {
		return olyGeoDragging && (moveMode == MoveMode.VIEW
				|| mode == EuclidianConstants.MODE_TRANSLATE_VIEW);
	}

	@Override
	protected void snapMoveView() {
		if (mouseLoc != null && startLoc != null && getView() != null) {
			getView().setCoordSystemFromMouseMove(
					mouseLoc.x - startLoc.x, mouseLoc.y - startLoc.y, MoveMode.VIEW);
			return;
		}
		super.snapMoveView();
	}

	@Override
	protected boolean shouldCancelDrag() {
		int dx = Math.abs(olyGeoDragX - olyGeoPressX);
		int dy = Math.abs(olyGeoDragY - olyGeoPressY);
		if (moveMode == MoveMode.VIEW || mode == EuclidianConstants.MODE_TRANSLATE_VIEW) {
			if (dx > 2 || dy > 2) {
				return false;
			}
		} else if (dx > 5 || dy > 5) {
			return false;
		}
		return super.shouldCancelDrag();
	}

	private boolean hasPendingNewerMouseEvent(MouseEvent current) {
		if (mode == EuclidianConstants.MODE_PEN
				|| mode == EuclidianConstants.MODE_FREEHAND_SHAPE
				|| mode == EuclidianConstants.MODE_FREEHAND_FUNCTION) {
			return false;
		}
		EventQueue queue = Toolkit.getDefaultToolkit().getSystemEventQueue();
		AWTEvent next = queue.peekEvent(current.getID());
		if (next instanceof MouseEvent nextMouse) {
			return nextMouse.getSource() == current.getSource()
					&& nextMouse.getModifiersEx() == current.getModifiersEx();
		}
		return false;
	}

	List<GeoPointND> getOlyGeoSelectedPoints() {
		return Collections.unmodifiableList(getSelectedPointList());
	}

	List<GeoLineND> getOlyGeoSelectedLines() {
		return Collections.unmodifiableList(getSelectedLineList());
	}

	List<GeoSegmentND> getOlyGeoSelectedSegments() {
		return Collections.unmodifiableList(getSelectedSegmentList());
	}

	List<GeoConicND> getOlyGeoSelectedConics() {
		return Collections.unmodifiableList(getSelectedConicNDList());
	}

	List<GeoPolygon> getOlyGeoSelectedPolygons() {
		return Collections.unmodifiableList(getSelectedPolygonList());
	}

	List<GeoPolyLine> getOlyGeoSelectedPolyLines() {
		return Collections.unmodifiableList(getSelectedPolyLineList());
	}

	List<GeoFunction> getOlyGeoSelectedFunctions() {
		return Collections.unmodifiableList(getSelectedFunctionList());
	}

	List<GeoCurveCartesian> getOlyGeoSelectedCurves() {
		return Collections.unmodifiableList(getSelectedCurveList());
	}

	List<GeoElement> getOlyGeoSelectedGeos() {
		return Collections.unmodifiableList(getSelectedGeoList());
	}

	@Override
	public void mouseClicked(MouseEvent e) {
		// let mousePressed and mouseReleased take care of this
	}

	@Override
	public void mousePressed(MouseEvent e) {
		olyGeoPointerDown = true;
		olyGeoDragging = false;
		olyGeoPressX = e.getX();
		olyGeoPressY = e.getY();
		olyGeoDragX = e.getX();
		olyGeoDragY = e.getY();
		if (getView() instanceof EuclidianViewD viewD) {
			viewD.getSmoothCamera().stop();
		}
		AbstractEvent event = MouseEventD.wrapEvent(e);
		closePopups(event.getX(), event.getY(), null);
		wrapMousePressed(event);
		boolean rightClick = app.isRightClick(event) || e.isPopupTrigger();
		if (!rightClick) {
			prepareModeForFreehand();
		}
		moveCounter = 0;
		event.release();
		if (getView() instanceof EuclidianViewD viewD) {
			if (rightClick) {
				viewD.getCanvasFeedback().clearHoverImmediate();
				viewD.setToolTipText(null);
			} else {
				viewD.getCanvasFeedback().onPointerPressed(e.getX(), e.getY());
			}
		}
	}

	@Override
	public void mouseDragged(MouseEvent e) {
		olyGeoPointerDown = true;
		olyGeoDragging = true;
		olyGeoDragX = e.getX();
		olyGeoDragY = e.getY();
		if (hasPendingNewerMouseEvent(e)) {
			return;
		}
		AbstractEvent event = MouseEventD.wrapEvent(e);
		// no capture in desktop
		wrapMouseDragged(event, true);
		moveCounter++;
		event.release();
		if (getView() instanceof EuclidianViewD viewD) {
			viewD.getCanvasFeedback().onPointerDragged(e.getX(), e.getY());
		}
	}

	@Override
	public void mouseReleased(MouseEvent e) {
		boolean wasPanning = isOlyGeoViewPanning();
		olyGeoPointerDown = false;
		olyGeoDragging = false;
		AbstractEvent event = MouseEventD.wrapEvent(e);
		if (moveCounter < 2) {
			this.resetModeAfterFreehand();
		}
		wrapMouseReleased(event);
		this.resetModeAfterFreehand();
		event.release();
		if (getView() instanceof EuclidianViewD viewD) {
			if (wasPanning) {
				viewD.scheduleBackgroundCacheRebuild();
			}
			viewD.getCanvasFeedback().onPointerReleased(e.getX(), e.getY());
		}
	}

	@Override
	public void mouseMoved(MouseEvent e) {
		olyGeoPointerDown = false;
		olyGeoDragging = false;
		if (hasPendingNewerMouseEvent(e)) {
			return;
		}
		AbstractEvent event = MouseEventD.wrapEvent(e);
		wrapMouseMoved(event);
		event.release();
		if (getView() instanceof EuclidianViewD viewD) {
			OlyGeoCanvasFeedbackD feedback = viewD.getCanvasFeedback();
			feedback.onPointerMoved(e.getX(), e.getY());
			if (feedback.hasPointSnap() && viewD.getPreviewDrawable() != null) {
				viewD.getPreviewDrawable().updateMousePos(
						feedback.getSnapXRW(), feedback.getSnapYRW());
				viewD.getJPanel().repaint();
			}
		}
	}

	@Override
	public void mouseEntered(MouseEvent e) {
		wrapMouseEntered();
	}

	@Override
	public void mouseExited(MouseEvent e) {
		AbstractEvent event = MouseEventD.wrapEvent(e);
		wrapMouseExited(event);
		event.release();
		if (getView() instanceof EuclidianViewD viewD) {
			viewD.getCanvasFeedback().onPointerExited();
		}
	}

	/*
	 * public void focusGained(FocusEvent e) { initToolTipManager(); }
	 *
	 * public void focusLost(FocusEvent e) { resetToolTipManager(); }
	 */

	@Override
	public void initToolTipManager() {
		// set tooltip manager
		ToolTipManager ttm = ToolTipManager.sharedInstance();
		ttm.setInitialDelay(defaultInitialDelay / 2);
		ttm.setEnabled(((AppD) app).getAllowToolTips());
	}

	@Override
	public void resetToolTipManager() {
		ToolTipManager ttm = ToolTipManager.sharedInstance();
		ttm.setInitialDelay(defaultInitialDelay);
	}

	/* ****************************************************** */

	/*
	 * final protected void transformCoords(boolean usePointCapturing) { // calc
	 * real world coords calcRWcoords();
	 *
	 * if (usePointCapturing) { double pointCapturingPercentage = 1; switch
	 * (view.getPointCapturingMode()) { case
	 * EuclidianConstants.POINT_CAPTURING_AUTOMATIC: if
	 * (!view.isGridOrAxesShown())break;
	 *
	 * case EuclidianView.POINT_CAPTURING_ON: pointCapturingPercentage = 0.125;
	 *
	 * case EuclidianView.POINT_CAPTURING_ON_GRID: // X = (x, y) ... next grid
	 * point double x = Kernel.roundToScale(xRW, view.gridDistances[0]); double
	 * y = Kernel.roundToScale(yRW, view.gridDistances[1]); // if |X - XRW| <
	 * gridInterval * pointCapturingPercentage then take the grid point double a
	 * = Math.abs(x - xRW); double b = Math.abs(y - yRW); if (a <
	 * view.gridDistances[0] * pointCapturingPercentage && b <
	 * view.gridDistances[1] * pointCapturingPercentage) { xRW = x; yRW = y;
	 * mouseLoc.x = view.toScreenCoordX(xRW); mouseLoc.y =
	 * view.toScreenCoordY(yRW); }
	 *
	 * default: // point capturing off } } }
	 */

	// fetch the two selected points
	/*
	 * protected void join(){ GeoPoint[] points = getSelectedPoints(); GeoLine
	 * line = kernel.Line(null, points[0], points[1]); }
	 */

	@Override
	public void componentResized(ComponentEvent e) {
		// tell the view that it was resized
		getView().updateSize();
	}

	@Override
	public void componentShown(ComponentEvent e) {
		// do nothing
	}

	@Override
	public void componentHidden(ComponentEvent e) {
		// do nothing
	}

	@Override
	public void componentMoved(ComponentEvent e) {
		// do nothing
	}

	/**
	 * Zooms in or out using mouse wheel
	 */
	@Override
	public void mouseWheelMoved(MouseWheelEvent e) {
		if (!isTextfieldHasFocus()
				&& getView() instanceof EuclidianViewD viewD
				&& viewD.getOpenedComboBox() == null
				&& allowMouseWheel(e.isShiftDown() || e.isMetaDown())
				&& viewD.isZoomable()
				&& viewD.isShowing()) {
			double rawRotation = e.getPreciseWheelRotation();
			boolean preciseDevice = Math.abs(rawRotation) < 0.85;
			double rotation = Math.max(-4.0, Math.min(4.0, rawRotation));
			if (rotation != 0.0) {
				double factor = Math.exp(-rotation * (e.isAltDown() ? 0.24 : 0.16));
				viewD.getSmoothCamera().addWheelZoom(
						e.getX(), e.getY(), factor, preciseDevice);
				if (app.isSaved()) {
					app.setUnsaved();
				}
			}
			return;
		}
		wrapMouseWheelMoved(
				e.getX(),
				e.getY(),
				e.getPreciseWheelRotation(),
				e.isShiftDown() || e.isMetaDown(),
				e.isAltDown());
	}

	@Override
	public void addListenersTo(Component evjpanel) {
		evjpanel.addMouseMotionListener(this);
		evjpanel.addMouseListener(this);
		evjpanel.addMouseWheelListener(this);
		evjpanel.addComponentListener(this);
	}
}
