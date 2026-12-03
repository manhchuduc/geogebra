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

package org.geogebra.desktop.main;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;

import org.geogebra.common.jre.io.MyXMLioJre;
import org.geogebra.common.kernel.commands.AlgebraTest;
import org.geogebra.desktop.headless.AppDNoGui;
import org.geogebra.desktop.headless.GFileHandler;
import org.geogebra.desktop.main.SessionRecoveryManagerD.SessionEndpoint;
import org.geogebra.desktop.main.SessionRecoveryManagerD.SessionMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionRecoveryManagerDTest {

	@TempDir
	Path tempDir;

	private static final class HeadlessEndpoint implements SessionEndpoint {
		private final AppDNoGui app;
		private File currentFile;
		private int stateChanges;

		HeadlessEndpoint() {
			this.app = AlgebraTest.createApp();
		}

		void eval(String command) {
			app.getGgbApi().evalCommand(command);
			app.setUnsaved();
		}

		String value(String label) {
			return app.getGgbApi().getValueString(label);
		}

		void saveTo(File file) throws IOException {
			try (FileOutputStream fos = new FileOutputStream(file);
					BufferedOutputStream bos = new BufferedOutputStream(fos)) {
				((MyXMLioJre) app.getXMLio()).writeGeoGebraFile(bos, false);
			}
			this.currentFile = file;
			app.setSaved();
		}

		@Override
		public boolean hasContent() {
			return !app.getKernel().getConstruction().isEmpty()
					|| (!app.isSaved() && app.getKernel().hasMacros());
		}

		@Override
		public boolean isSaved() {
			return app.isSaved();
		}

		@Override
		public File getCurrentFile() {
			return currentFile;
		}

		@Override
		public void writeSessionSnapshot(File destination) throws IOException {
			try (FileOutputStream fos = new FileOutputStream(destination);
					BufferedOutputStream bos = new BufferedOutputStream(fos)) {
				((MyXMLioJre) app.getXMLio()).writeGeoGebraFile(bos, false);
			}
		}

		@Override
		public boolean loadOriginalSavedFile(File originalFile) {
			try (FileInputStream fis = new FileInputStream(originalFile)) {
				boolean ok = GFileHandler.loadXML(app, fis, false);
				if (ok) {
					currentFile = originalFile;
					app.setSaved();
				}
				return ok;
			} catch (Exception e) {
				return false;
			}
		}

		@Override
		public boolean loadRecoveryDraftFile(File snapshotFile) {
			try (FileInputStream fis = new FileInputStream(snapshotFile)) {
				boolean ok = GFileHandler.loadXML(app, fis, false);
				if (ok) {
					currentFile = null;
					app.setUnsaved();
				}
				return ok;
			} catch (Exception e) {
				return false;
			}
		}

		@Override
		public void onRecoveryStateChanged() {
			stateChanges++;
		}
	}

	@Test
	void unsavedSessionIsCapturedAndRestoredAsUntitledDraft() throws IOException {
		SessionRecoveryManagerD manager =
				new SessionRecoveryManagerD(tempDir.resolve("session").toFile());
		File originalFile = tempDir.resolve("geometry.ggb").toFile();

		HeadlessEndpoint firstSession = new HeadlessEndpoint();
		firstSession.eval("a = 5");
		firstSession.saveTo(originalFile);
		// Edit after saving, then close choosing "Don't Save"
		firstSession.eval("b = a + 7");
		assertFalse(firstSession.isSaved());

		assertTrue(manager.capturePreviousSession(firstSession));
		assertTrue(firstSession.stateChanges > 0);
		assertTrue(manager.hasPreviousSession());
		assertTrue(manager.shouldPromptOnStartup());

		SessionMetadata meta = manager.getPreviousSessionMetadata();
		assertNotNull(meta);
		assertFalse(meta.isSaved());
		assertFalse(meta.isCrashed());
		assertFalse(meta.isPrompted());
		assertEquals("geometry.ggb", meta.getDisplayName());

		// Restore in a fresh launch
		HeadlessEndpoint secondSession = new HeadlessEndpoint();
		assertTrue(manager.restorePreviousSession(secondSession));
		assertEquals("a = 5", secondSession.value("a"));
		assertEquals("b = 12", secondSession.value("b"));
		assertNull(secondSession.getCurrentFile());
		assertFalse(secondSession.isSaved());
		assertFalse(manager.shouldPromptOnStartup());
	}

	@Test
	void savedSessionDoesNotPromptOnStartupButCanBeRestoredManually() throws IOException {
		SessionRecoveryManagerD manager =
				new SessionRecoveryManagerD(tempDir.resolve("session").toFile());
		File savedFile = tempDir.resolve("saved-work.ggb").toFile();

		HeadlessEndpoint firstSession = new HeadlessEndpoint();
		firstSession.eval("p = 42");
		firstSession.saveTo(savedFile);
		assertTrue(firstSession.isSaved());

		assertTrue(manager.capturePreviousSession(firstSession));
		assertTrue(manager.hasPreviousSession());
		assertFalse(manager.shouldPromptOnStartup());

		// Restoring opens the original saved file directly
		HeadlessEndpoint secondSession = new HeadlessEndpoint();
		assertTrue(manager.restorePreviousSession(secondSession));
		assertEquals("p = 42", secondSession.value("p"));
		assertEquals(savedFile, secondSession.getCurrentFile());
		assertTrue(secondSession.isSaved());

		// If original saved file is deleted later, restore falls back to snapshot as draft
		assertTrue(savedFile.delete());
		HeadlessEndpoint thirdSession = new HeadlessEndpoint();
		assertTrue(manager.restorePreviousSession(thirdSession));
		assertEquals("p = 42", thirdSession.value("p"));
		assertNull(thirdSession.getCurrentFile());
		assertFalse(thirdSession.isSaved());
	}

	@Test
	void periodicActiveAutosaveDoesNotOverwritePreviousSessionUntilCrashPromotion() {
		SessionRecoveryManagerD manager =
				new SessionRecoveryManagerD(tempDir.resolve("session").toFile());

		// Completed previous session
		HeadlessEndpoint previous = new HeadlessEndpoint();
		previous.eval("n = 1");
		previous.eval("A = (1, 2)");
		assertTrue(manager.capturePreviousSession(previous));

		// Running session autosaves periodically
		HeadlessEndpoint running = new HeadlessEndpoint();
		running.eval("n = 99");
		running.eval("B = (3, 4)");
		assertTrue(manager.saveActiveSession(running));

		// While running, File -> Restore Previous Session still sees the previous session (n = 1)
		HeadlessEndpoint checker = new HeadlessEndpoint();
		assertTrue(manager.restorePreviousSession(checker));
		assertEquals("n = 1", checker.value("n"));
		assertEquals("A = (1, 2)", checker.value("A"));

		// Simulate crash and restart: promoteActiveSessionIfPresent moves active -> previous
		manager.promoteActiveSessionIfPresent();
		assertTrue(manager.shouldPromptOnStartup());
		SessionMetadata meta = manager.getPreviousSessionMetadata();
		assertNotNull(meta);
		assertTrue(meta.isCrashed());
		assertFalse(meta.isSaved());

		HeadlessEndpoint recovered = new HeadlessEndpoint();
		assertTrue(manager.restorePreviousSession(recovered));
		assertEquals("n = 99", recovered.value("n"));
		assertEquals("B = (3, 4)", recovered.value("B"));
		assertNull(recovered.getCurrentFile());
		assertFalse(recovered.isSaved());
	}

	@Test
	void emptySessionDoesNotOverwriteExistingPreviousSession() {
		SessionRecoveryManagerD manager =
				new SessionRecoveryManagerD(tempDir.resolve("session").toFile());

		HeadlessEndpoint nonEmpty = new HeadlessEndpoint();
		nonEmpty.eval("k = 17");
		assertTrue(manager.capturePreviousSession(nonEmpty));

		HeadlessEndpoint empty = new HeadlessEndpoint();
		assertFalse(empty.hasContent());
		assertFalse(manager.capturePreviousSession(empty));
		assertFalse(manager.saveActiveSession(empty));

		HeadlessEndpoint restored = new HeadlessEndpoint();
		assertTrue(manager.restorePreviousSession(restored));
		assertEquals("k = 17", restored.value("k"));
	}

	@Test
	void decliningStartupPromptSuppressesFutureDialogsWhileKeepingManualRestore() {
		SessionRecoveryManagerD manager =
				new SessionRecoveryManagerD(tempDir.resolve("session").toFile());

		HeadlessEndpoint session = new HeadlessEndpoint();
		session.eval("m = 33");
		assertTrue(manager.capturePreviousSession(session));
		assertTrue(manager.shouldPromptOnStartup());

		// User clicks "Not Now" on startup dialog
		manager.markStartupPromptHandled();
		assertFalse(manager.shouldPromptOnStartup());
		assertTrue(manager.hasPreviousSession());

		// User can still restore manually from File menu later
		HeadlessEndpoint later = new HeadlessEndpoint();
		assertTrue(manager.restorePreviousSession(later));
		assertEquals("m = 33", later.value("m"));
	}

	@Test
	void lastNonEmptyClosedWindowWinsAcrossMultipleWindows() {
		SessionRecoveryManagerD manager =
				new SessionRecoveryManagerD(tempDir.resolve("session").toFile());

		HeadlessEndpoint window1 = new HeadlessEndpoint();
		window1.eval("v = 10");
		HeadlessEndpoint window2 = new HeadlessEndpoint();
		window2.eval("v = 20");
		HeadlessEndpoint emptyWindow3 = new HeadlessEndpoint();

		assertTrue(manager.capturePreviousSession(window1));
		assertTrue(manager.capturePreviousSession(window2));
		assertFalse(manager.capturePreviousSession(emptyWindow3));

		HeadlessEndpoint restored = new HeadlessEndpoint();
		assertTrue(manager.restorePreviousSession(restored));
		assertEquals("v = 20", restored.value("v"));
	}
}
