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

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

import org.geogebra.common.GeoGebraConstants;
import org.geogebra.common.util.debug.Log;
import org.geogebra.desktop.util.UtilD;

/**
 * Manages capturing, periodic autosaving, crash promotion, and restoring of
 * the previous GeoGebra Desktop session.
 *
 * <p>Uses two slots on disk inside the session directory:
 * <ul>
 *   <li>{@code active-session.ggb/.properties}: periodic autosave of the
 *       currently running unsaved session so an unexpected crash can be
 *       recovered without overwriting the previous completed session.</li>
 *   <li>{@code previous-session.ggb/.properties}: the most recent non-empty
 *       session (from closing a window, clicking File -&gt; New, or promoted
 *       from an uncleaned active session after a crash).</li>
 * </ul>
 */
public class SessionRecoveryManagerD {

	private static final String SESSION_DIR_NAME = "session";
	private static final String PREVIOUS_GGB_NAME = "previous-session.ggb";
	private static final String PREVIOUS_META_NAME = "previous-session.properties";
	private static final String ACTIVE_GGB_NAME = "active-session.ggb";
	private static final String ACTIVE_META_NAME = "active-session.properties";

	private static final String KEY_TIMESTAMP = "timestamp";
	private static final String KEY_SAVED = "saved";
	private static final String KEY_CRASHED = "crashed";
	private static final String KEY_PROMPTED = "prompted";
	private static final String KEY_ORIGINAL_FILE = "originalFile";
	private static final String KEY_DISPLAY_NAME = "displayName";

	private static SessionRecoveryManagerD instance;

	private final File sessionDir;

	/**
	 * Immutable metadata describing a stored session snapshot.
	 */
	public static final class SessionMetadata {
		private final long timestamp;
		private final boolean saved;
		private final boolean crashed;
		private final boolean prompted;
		private final String originalFilePath;
		private final String displayName;

		/**
		 * @param timestamp epoch milliseconds when the snapshot was captured
		 * @param saved whether the session had no unsaved changes at capture time
		 * @param crashed whether the session was promoted from an uncleaned crash autosave
		 * @param prompted whether the startup recovery dialog was already handled
		 * @param originalFilePath original .ggb file path, or null
		 * @param displayName original file display name, or null
		 */
		public SessionMetadata(
				long timestamp,
				boolean saved,
				boolean crashed,
				boolean prompted,
				String originalFilePath,
				String displayName) {
			this.timestamp = timestamp;
			this.saved = saved;
			this.crashed = crashed;
			this.prompted = prompted;
			this.originalFilePath = (originalFilePath == null || originalFilePath.isEmpty())
					? null : originalFilePath;
			this.displayName = (displayName == null || displayName.isEmpty())
					? null : displayName;
		}

		/**
		 * @return epoch milliseconds when captured
		 */
		public long getTimestamp() {
			return timestamp;
		}

		/**
		 * @return true if the session had been explicitly saved
		 */
		public boolean isSaved() {
			return saved;
		}

		/**
		 * @return true if promoted from an uncleaned active session after a crash
		 */
		public boolean isCrashed() {
			return crashed;
		}

		/**
		 * @return true if startup prompt has already been shown/handled for this snapshot
		 */
		public boolean isPrompted() {
			return prompted;
		}

		/**
		 * @return original file path if known, or null
		 */
		public String getOriginalFilePath() {
			return originalFilePath;
		}

		/**
		 * @return original File if known, or null
		 */
		public File getOriginalFile() {
			return originalFilePath == null ? null : new File(originalFilePath);
		}

		/**
		 * @return display name of the original file if known, or null
		 */
		public String getDisplayName() {
			return displayName;
		}

		SessionMetadata withPrompted(boolean newPrompted) {
			return new SessionMetadata(
					timestamp, saved, crashed, newPrompted, originalFilePath, displayName);
		}
	}

	/**
	 * Abstraction over an application window so session recovery can be tested
	 * headlessly as well as run in full Desktop GUI mode.
	 */
	public interface SessionEndpoint {
		/**
		 * @return true if the current construction has objects or custom tools
		 */
		boolean hasContent();

		/**
		 * @return true if all changes in this window are saved
		 */
		boolean isSaved();

		/**
		 * @return currently associated .ggb file, or null if untitled
		 */
		File getCurrentFile();

		/**
		 * Serialize the current construction to a .ggb snapshot file.
		 *
		 * @param destination target file
		 * @throws IOException on write failure
		 */
		void writeSessionSnapshot(File destination) throws IOException;

		/**
		 * Open an existing saved .ggb file directly (preserving file binding and saved state).
		 *
		 * @param originalFile saved file
		 * @return true on success
		 */
		boolean loadOriginalSavedFile(File originalFile);

		/**
		 * Load a recovery .ggb snapshot as an untitled, unsaved draft.
		 *
		 * @param snapshotFile snapshot file
		 * @return true on success
		 */
		boolean loadRecoveryDraftFile(File snapshotFile);

		/**
		 * Called after stored recovery state changes (e.g. to refresh menus).
		 */
		void onRecoveryStateChanged();
	}

	/**
	 * Creates a session recovery manager backed by the given directory.
	 *
	 * @param sessionDir directory where session files are stored
	 */
	public SessionRecoveryManagerD(File sessionDir) {
		this.sessionDir = sessionDir;
	}

	/**
	 * @return shared desktop session recovery manager
	 */
	public static synchronized SessionRecoveryManagerD getInstance() {
		if (instance == null) {
			instance = new SessionRecoveryManagerD(resolveDefaultSessionDir());
		}
		return instance;
	}

	/**
	 * Resolves the default directory for session snapshots alongside GeoGebra preferences.
	 *
	 * @return default session directory
	 */
	static File resolveDefaultSessionDir() {
		String propertyFilePath = GeoGebraPreferencesD.getPropertyFileName();
		if (propertyFilePath != null && !propertyFilePath.isEmpty()) {
			File parent = new File(propertyFilePath).getAbsoluteFile().getParentFile();
			if (parent != null) {
				return new File(parent, SESSION_DIR_NAME);
			}
		}
		if (AppD.WINDOWS) {
			String appData = System.getenv("APPDATA");
			if (appData == null || appData.isEmpty()) {
				appData = System.getProperty("user.home");
			}
			return new File(new File(appData, "GeoGebra "
					+ GeoGebraConstants.SHORT_VERSION_STRING),
					SESSION_DIR_NAME);
		}
		File prefsDir = new File(GeoGebraPreferencesD.PREFS_PATH);
		File baseDir = prefsDir.getParentFile();
		if (baseDir != null) {
			return new File(baseDir, SESSION_DIR_NAME);
		}
		return new File(SESSION_DIR_NAME);
	}

	/**
	 * Adapts an {@link AppD} instance to {@link SessionEndpoint}.
	 *
	 * @param app desktop application
	 * @return session endpoint
	 */
	public static SessionEndpoint createEndpoint(final AppD app) {
		return new SessionEndpoint() {
			@Override
			public boolean hasContent() {
				return app.hasSessionContent();
			}

			@Override
			public boolean isSaved() {
				return app.isSaved();
			}

			@Override
			public File getCurrentFile() {
				return app.getCurrentFile();
			}

			@Override
			public void writeSessionSnapshot(File destination) throws IOException {
				try (FileOutputStream fos = new FileOutputStream(destination);
						BufferedOutputStream bos = new BufferedOutputStream(fos)) {
					app.getXMLio().writeGeoGebraFile(bos, false);
				}
			}

			@Override
			public boolean loadOriginalSavedFile(File originalFile) {
				if (app.isUsingFullGui() && app.getGuiManager() != null) {
					return app.getGuiManager().loadFile(originalFile, false);
				}
				return app.loadFile(originalFile, false);
			}

			@Override
			public boolean loadRecoveryDraftFile(File snapshotFile) {
				return app.loadRecoveryDraftFile(snapshotFile);
			}

			@Override
			public void onRecoveryStateChanged() {
				if (app.isUsingFullGui() && !app.isIniting()) {
					app.updateMenubar();
				}
			}
		};
	}

	/**
	 * @return directory where session files are stored
	 */
	public File getSessionDir() {
		return sessionDir;
	}

	/**
	 * Promotes an uncleaned active-session autosave (left over from an unexpected
	 * crash or force-quit) to the previous-session slot. Should be called once at
	 * application process startup.
	 */
	public synchronized void promoteActiveSessionIfPresent() {
		cleanupTempFiles();
		File activeGgb = getActiveGgbFile();
		File activeMeta = getActiveMetaFile();
		if (activeGgb.isFile() && activeGgb.length() > 0) {
			SessionMetadata activeInfo = readMetadata(activeMeta, activeGgb);
			long timestamp = activeInfo != null ? activeInfo.getTimestamp() : activeGgb.lastModified();
			String originalPath = activeInfo != null ? activeInfo.getOriginalFilePath() : null;
			String displayName = activeInfo != null ? activeInfo.getDisplayName() : null;
			SessionMetadata promoted = new SessionMetadata(
					timestamp, false, true, false, originalPath, displayName);
			try {
				ensureSessionDir();
				moveFileAtomically(activeGgb.toPath(), getPreviousGgbFile().toPath());
				writeMetadataAtomically(getPreviousMetaFile(), promoted);
				deleteQuietly(activeMeta);
			} catch (IOException e) {
				Log.warn("Failed to promote crashed active session: " + e.getMessage());
			}
		} else if (activeMeta.exists() || activeGgb.exists()) {
			deleteQuietly(activeGgb);
			deleteQuietly(activeMeta);
		}
	}

	/**
	 * @return true if a restorable previous session exists
	 */
	public synchronized boolean hasPreviousSession() {
		File previousGgb = getPreviousGgbFile();
		if (previousGgb.isFile() && previousGgb.length() > 0) {
			return true;
		}
		SessionMetadata meta = readMetadata(getPreviousMetaFile(), previousGgb);
		return meta != null && meta.isSaved()
				&& meta.getOriginalFile() != null && meta.getOriginalFile().isFile();
	}

	/**
	 * @return metadata for the previous session, or null if none is available
	 */
	public synchronized SessionMetadata getPreviousSessionMetadata() {
		if (!hasPreviousSession()) {
			return null;
		}
		File previousGgb = getPreviousGgbFile();
		SessionMetadata meta = readMetadata(getPreviousMetaFile(), previousGgb);
		if (meta != null) {
			return meta;
		}
		return new SessionMetadata(
				previousGgb.lastModified(), false, false, false, null, null);
	}

	/**
	 * @return true if the startup recovery prompt should be shown to the user
	 */
	public synchronized boolean shouldPromptOnStartup() {
		SessionMetadata meta = getPreviousSessionMetadata();
		return meta != null && (!meta.isSaved() || meta.isCrashed()) && !meta.isPrompted();
	}

	/**
	 * Marks the current previous session as already prompted so future launches
	 * do not nag again, while keeping the snapshot available in the File menu.
	 */
	public synchronized void markStartupPromptHandled() {
		SessionMetadata meta = getPreviousSessionMetadata();
		if (meta == null || meta.isPrompted()) {
			return;
		}
		try {
			ensureSessionDir();
			writeMetadataAtomically(getPreviousMetaFile(), meta.withPrompted(true));
		} catch (IOException e) {
			Log.warn("Failed to mark startup recovery prompt as handled: " + e.getMessage());
		}
	}

	/**
	 * Saves a periodic crash-recovery snapshot into the active-session slot
	 * without overwriting the previous-session slot.
	 *
	 * @param endpoint source application window
	 * @return true if a snapshot was written
	 */
	public synchronized boolean saveActiveSession(SessionEndpoint endpoint) {
		if (endpoint == null || !endpoint.hasContent() || endpoint.isSaved()) {
			return false;
		}
		return writeSnapshotSlot(
				endpoint,
				getActiveGgbFile(),
				getActiveMetaFile(),
				false,
				false,
				false);
	}

	/**
	 * Removes the active-session autosave files (e.g. after clean exit or explicit save).
	 */
	public synchronized void clearActiveSession() {
		deleteQuietly(getActiveGgbFile());
		deleteQuietly(getActiveMetaFile());
	}

	/**
	 * Captures the endpoint's current construction as the new previous session
	 * (used on normal exit and before File -&gt; New). Empty constructions are
	 * ignored so they never overwrite a valid previous session.
	 *
	 * @param endpoint source application window
	 * @return true if a non-empty snapshot was captured
	 */
	public synchronized boolean capturePreviousSession(SessionEndpoint endpoint) {
		if (endpoint == null || !endpoint.hasContent()) {
			return false;
		}
		boolean saved = endpoint.isSaved();
		boolean written = writeSnapshotSlot(
				endpoint,
				getPreviousGgbFile(),
				getPreviousMetaFile(),
				saved,
				false,
				false);
		if (written) {
			clearActiveSession();
			endpoint.onRecoveryStateChanged();
		}
		return written;
	}

	/**
	 * Restores the previous session into the given endpoint.
	 *
	 * <p>If the previous session was saved and its original .ggb file still exists,
	 * opens that file directly. Otherwise loads the snapshot as an untitled,
	 * unsaved draft so pressing Save prompts Save As instead of overwriting any
	 * original file.
	 *
	 * @param endpoint target application window
	 * @return true if restoration succeeded
	 */
	public synchronized boolean restorePreviousSession(SessionEndpoint endpoint) {
		if (endpoint == null) {
			return false;
		}
		SessionMetadata meta = getPreviousSessionMetadata();
		if (meta == null) {
			return false;
		}

		boolean success = false;
		File originalFile = meta.getOriginalFile();
		if (meta.isSaved() && originalFile != null && originalFile.isFile()) {
			success = endpoint.loadOriginalSavedFile(originalFile);
		}
		if (!success) {
			File previousGgb = getPreviousGgbFile();
			if (previousGgb.isFile() && previousGgb.length() > 0) {
				success = endpoint.loadRecoveryDraftFile(previousGgb);
			}
		}

		if (success) {
			markStartupPromptHandled();
			endpoint.onRecoveryStateChanged();
		}
		return success;
	}

	private boolean writeSnapshotSlot(
			SessionEndpoint endpoint,
			File targetGgb,
			File targetMeta,
			boolean saved,
			boolean crashed,
			boolean prompted) {
		File tempGgb = new File(sessionDir, targetGgb.getName() + ".tmp");
		try {
			ensureSessionDir();
			endpoint.writeSessionSnapshot(tempGgb);
			if (!tempGgb.isFile() || tempGgb.length() == 0) {
				deleteQuietly(tempGgb);
				return false;
			}
			moveFileAtomically(tempGgb.toPath(), targetGgb.toPath());
			File currentFile = endpoint.getCurrentFile();
			String originalPath = currentFile != null ? currentFile.getAbsolutePath() : null;
			String displayName = currentFile != null ? currentFile.getName() : null;
			SessionMetadata meta = new SessionMetadata(
					System.currentTimeMillis(),
					saved,
					crashed,
					prompted,
					originalPath,
					displayName);
			writeMetadataAtomically(targetMeta, meta);
			return true;
		} catch (Exception e) {
			deleteQuietly(tempGgb);
			Log.warn("Failed to write session snapshot " + targetGgb.getName() + ": " + e.getMessage());
			return false;
		}
	}

	private void ensureSessionDir() throws IOException {
		if (!sessionDir.exists() && !sessionDir.mkdirs() && !sessionDir.exists()) {
			throw new IOException("Could not create session directory: " + sessionDir);
		}
	}

	private void writeMetadataAtomically(File targetMeta, SessionMetadata meta) throws IOException {
		Properties props = new Properties();
		props.setProperty(KEY_TIMESTAMP, Long.toString(meta.getTimestamp()));
		props.setProperty(KEY_SAVED, Boolean.toString(meta.isSaved()));
		props.setProperty(KEY_CRASHED, Boolean.toString(meta.isCrashed()));
		props.setProperty(KEY_PROMPTED, Boolean.toString(meta.isPrompted()));
		if (meta.getOriginalFilePath() != null) {
			props.setProperty(KEY_ORIGINAL_FILE, meta.getOriginalFilePath());
		}
		if (meta.getDisplayName() != null) {
			props.setProperty(KEY_DISPLAY_NAME, meta.getDisplayName());
		}

		File tempMeta = new File(sessionDir, targetMeta.getName() + ".tmp");
		try (FileOutputStream fos = new FileOutputStream(tempMeta);
				OutputStreamWriter writer = new OutputStreamWriter(fos, StandardCharsets.UTF_8)) {
			props.store(writer, "GeoGebra Desktop Session Recovery Metadata");
		} catch (IOException e) {
			deleteQuietly(tempMeta);
			throw e;
		}
		moveFileAtomically(tempMeta.toPath(), targetMeta.toPath());
	}

	private SessionMetadata readMetadata(File metaFile, File fallbackGgb) {
		if (!metaFile.isFile()) {
			return null;
		}
		Properties props = new Properties();
		try (FileInputStream fis = new FileInputStream(metaFile);
				InputStreamReader reader = new InputStreamReader(fis, StandardCharsets.UTF_8)) {
			props.load(reader);
			long defaultTs = fallbackGgb.isFile() ? fallbackGgb.lastModified() : 0L;
			long timestamp = parseLong(props.getProperty(KEY_TIMESTAMP), defaultTs);
			boolean saved = Boolean.parseBoolean(props.getProperty(KEY_SAVED, "false"));
			boolean crashed = Boolean.parseBoolean(props.getProperty(KEY_CRASHED, "false"));
			boolean prompted = Boolean.parseBoolean(props.getProperty(KEY_PROMPTED, "false"));
			String originalPath = props.getProperty(KEY_ORIGINAL_FILE);
			String displayName = props.getProperty(KEY_DISPLAY_NAME);
			return new SessionMetadata(
					timestamp, saved, crashed, prompted, originalPath, displayName);
		} catch (Exception e) {
			Log.warn("Failed to read session metadata " + metaFile.getName() + ": " + e.getMessage());
			return null;
		}
	}

	private static long parseLong(String value, long fallback) {
		if (value == null || value.isEmpty()) {
			return fallback;
		}
		try {
			return Long.parseLong(value.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static void moveFileAtomically(Path source, Path target) throws IOException {
		try {
			Files.move(source, target,
					StandardCopyOption.REPLACE_EXISTING,
					StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private void cleanupTempFiles() {
		if (!sessionDir.isDirectory()) {
			return;
		}
		File[] files = sessionDir.listFiles((dir, name) -> name.endsWith(".tmp"));
		if (files != null) {
			for (File file : files) {
				deleteQuietly(file);
			}
		}
	}

	private static void deleteQuietly(File file) {
		if (file != null && file.exists()) {
			UtilD.delete(file);
		}
	}

	File getPreviousGgbFile() {
		return new File(sessionDir, PREVIOUS_GGB_NAME);
	}

	File getPreviousMetaFile() {
		return new File(sessionDir, PREVIOUS_META_NAME);
	}

	File getActiveGgbFile() {
		return new File(sessionDir, ACTIVE_GGB_NAME);
	}

	File getActiveMetaFile() {
		return new File(sessionDir, ACTIVE_META_NAME);
	}
}
