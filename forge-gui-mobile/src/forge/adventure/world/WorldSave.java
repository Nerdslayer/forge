package forge.adventure.world;

import com.badlogic.gdx.utils.TimeUtils;
import forge.Forge;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import forge.adventure.data.DifficultyData;
import forge.adventure.player.AdventurePlayer;
import forge.adventure.pointofintrest.PointOfInterest;
import forge.adventure.pointofintrest.PointOfInterestChanges;
import forge.adventure.scene.GameScene;
import forge.adventure.scene.MapViewScene;
import forge.adventure.scene.SaveLoadScene;
import forge.adventure.shop.ShopCatalog;
import forge.adventure.scene.StartScene;
import forge.adventure.stage.PointOfInterestMapSprite;
import forge.adventure.stage.WorldStage;
import forge.adventure.util.*;
import forge.card.CardEdition;
import forge.card.ColorSet;
import forge.deck.Deck;
import forge.gui.GuiBase;
import forge.localinstance.properties.ForgeConstants;
import forge.player.GamePlayerUtil;
import forge.util.FileUtil;
import forge.util.ZipUtil;

import java.io.*;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Represents everything that will be saved, like the player and the world.
 */
public class WorldSave {

    static final public int AUTO_SAVE_SLOT = -1;
    static final public int QUICK_SAVE_SLOT = -2;
    static final public int INVALID_SAVE_SLOT = -3;
    private static final int VERSION_BACKUPS_KEPT = 2;
    static final WorldSave currentSave = new WorldSave();
    public WorldSaveHeader header = new WorldSaveHeader();
    private final AdventurePlayer player = new AdventurePlayer();
    private final World world = new World();
    private final PointOfInterestChanges.Map pointOfInterestChanges = new PointOfInterestChanges.Map();
    private final ShopCatalog shopCatalog = new ShopCatalog();


    private final SignalList onLoadList = new SignalList();
    private static long lastPreviewTimestamp = 0L;
    private static final long COOLDOWN_WINDOW_MS = 800L;
    private static final Object SAVE_WRITE_LOCK = new Object();
    private static long saveRevision;
    private static volatile Future<?> versionBackup;
    private static final ExecutorService SAVE_EXECUTOR =
        Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "Forge-Adventure-Save");
            thread.setDaemon(true);
            return thread;
        });

    public final World getWorld() {
        return world;
    }

    public AdventurePlayer getPlayer() {
        return player;
    }

    public ShopCatalog getShopCatalog() {
        return shopCatalog;
    }

    public void onLoad(Runnable run) {
        onLoadList.add(run);
    }

    public PointOfInterestChanges getPointOfInterestChanges(String id) {
        if (id == null) { // fallback
            return new PointOfInterestChanges();
        }

        PointOfInterestChanges changes = pointOfInterestChanges.get(id);
        if (changes == null) {
            changes = new PointOfInterestChanges();
            pointOfInterestChanges.put(id, changes);
        }

        return changes;
    }

    static public boolean load(int currentSlot) {
        JSONStringLoader.clearCache();
        CardUtil.clearPriceCache();
        Forge.getLocalizer().loadAdventureBundle(Config.instance().getPlanePath(Config.instance().getSettingData().plane) + "languages/");

        String fileName = WorldSave.getSaveFile(currentSlot);
        if (!new File(fileName).exists())
            return false;
        new File(getSaveDir()).mkdirs();
        try {
            try (FileInputStream fos = new FileInputStream(fileName);
                 InflaterInputStream inf = new InflaterInputStream(fos);
                 ObjectInputStream oos = new ObjectInputStream(inf)) {
                WorldSaveHeader candidateHeader = (WorldSaveHeader) oos.readObject();
                SaveFileData mainData = (SaveFileData) oos.readObject();
                String missing = AdventureContentPacks.get().missingSavedCards(mainData.readSubData("player"));
                if (missing != null) {
                    forge.gui.GuiBase.getInterface().showOptionDialog("Required custom card is missing: " + missing + ". Restore the custom cards before loading this save.", "Save not loaded", null, java.util.List.of("OK"), 0);
                    return false;
                }
                String location = AdventureContentPacks.get().missingSavedLocation(mainData.readSubData("world"));
                if (location != null) {
                    forge.gui.GuiBase.getInterface().showOptionDialog("Required location is missing: " + location + ". Restore its content before loading this save.", "Save not loaded", null, java.util.List.of("OK"), 0);
                    return false;
                }
                Forge.invokeWorldSave = true; // Validated load; this is for the dispose-method check.
                currentSave.header = candidateHeader;
                currentSave.player.load(mainData.readSubData("player"));
                GamePlayerUtil.getGuiPlayer().setName(currentSave.player.getName());
                try {
                    currentSave.world.load(mainData.readSubData("world"));
                    currentSave.pointOfInterestChanges.load(mainData.readSubData("pointOfInterestChanges"));
                    currentSave.shopCatalog.load(mainData.readSubData("shopCatalog"));
                    WorldStage.getInstance().load(mainData.readSubData("worldStage"));

                } catch (Exception e) {
                    System.err.println("Generating New World");
                    if (!currentSave.world.generateNew(0))
                        return false;
                }

                String recovered = ChallengeProgress.recoverHistory(currentSave.player, currentSave.pointOfInterestChanges);
                if (!recovered.isEmpty()) {
                    WorldStage.getInstance().setExtraAnnouncement(recovered);
                }
                currentSave.onLoadList.emit();

            }
        } catch (ClassNotFoundException | IOException e) {
            e.printStackTrace();
            return false;
        }
        synchronized (SAVE_WRITE_LOCK) {
            saveRevision++;
        }
        try {
            AdventureExit.PROGRESS.checkpoint(currentSave.header.saveDate.getTime(), currentSave.captureProgress());
        } catch (RuntimeException e) {
            // Comparison failures should warn conservatively, without preventing a usable save from loading.
            e.printStackTrace();
            AdventureExit.PROGRESS.checkpoint(currentSave.header.saveDate.getTime(), new HashMap<>());
            AdventureExit.PROGRESS.markChanged();
        }
        return true;
    }

    public static boolean isSafeFile(String name) {
        return filenameToSlot(name) != INVALID_SAVE_SLOT;
    }

    static public int filenameToSlot(String name) {
        if (name.equals("auto_save.sav"))
            return AUTO_SAVE_SLOT;
        if (name.equals("quick_save.sav"))
            return QUICK_SAVE_SLOT;
        if (!name.contains("_") || !name.endsWith(".sav"))
            return INVALID_SAVE_SLOT;
        return Integer.parseInt(name.split("_")[0]);
    }

    static public String filename(int slot) {
        if (slot == AUTO_SAVE_SLOT)
            return "auto_save.sav";
        if (slot == QUICK_SAVE_SLOT)
            return "quick_save.sav";
        return slot + "_save_slot.sav";
    }

    public static String getSaveDir() {
        return ForgeConstants.USER_ADVENTURE_DIR + Config.instance().getPlane();
    }

    public static String getSaveFile(int slot) {
        return ForgeConstants.USER_ADVENTURE_DIR + Config.instance().getPlane() + File.separator + filename(slot);
    }

    /**
     * Zips the adventure folder the first time a new build opens adventure mode. A build that cannot read part of
     * a save loads what it can, and the next save writes that loss over the original.
     */
    public static synchronized void backupOnVersionChange() {
        if (versionBackup != null && !versionBackup.isDone())
            return;
        FileHandle buildTxt = GuiBase.isAndroid() ? Gdx.files.internal("build.txt") : Gdx.files.classpath("build.txt");
        String build = Forge.getDeviceAdapter().getVersionString() + (buildTxt.exists() ? " " + buildTxt.readString().trim() : "");
        File backupDir = new File(ForgeConstants.USER_ADVENTURE_BACKUP_DIR);
        File marker = new File(backupDir, "build.txt");
        if (build.equals(FileUtil.readFileToString(marker)))
            return;
        // Queued before Adventure opens. Async autosaves use this same executor.
        versionBackup = SAVE_EXECUTOR.submit(() -> {
            File backup = new File(backupDir, ZipUtil.newAdvBackupName());
            boolean backedUp = false;
            try {
                if (!backupDir.isDirectory() && !backupDir.mkdirs())
                    throw new IOException("Could not create backup directory: " + backupDir);
                if (!hasSaveFiles()) {
                    FileUtil.writeFile(marker, build);
                    return;
                }
                ZipUtil.zip(new File(ForgeConstants.USER_ADVENTURE_DIR), backupDir, backup.getName());
                if (!ZipUtil.isValidZip(backup))
                    throw new IOException("Backup verification failed: " + backup);
                String prefix = ZipUtil.backupAdvFile.replace(".adv", "_");
                File[] backups = backupDir.listFiles((dir, name) -> name.startsWith(prefix) && name.endsWith(".adv"));
                // Names carry the timestamp, so reverse name order is newest first
                Arrays.sort(backups, Comparator.reverseOrder());
                for (int i = VERSION_BACKUPS_KEPT; i < backups.length; i++)
                    backups[i].delete();
                FileUtil.writeFile(marker, build);
                backedUp = true;
            } catch (Exception e) {
                backup.delete();
                e.printStackTrace();
            }
            boolean result = backedUp;
            Gdx.app.postRunnable(() -> StartScene.instance().showVersionBackupResult(result));
        });
    }

    private static void awaitVersionBackup() throws IOException {
        Future<?> backup = versionBackup;
        if (backup == null)
            return;
        try {
            backup.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while waiting for the Adventure version backup", e);
        } catch (ExecutionException e) {
            throw new IOException("Adventure version backup did not finish normally", e.getCause());
        }
    }

    private static boolean hasSaveFiles() throws IOException {
        Path dir = Paths.get(ForgeConstants.USER_ADVENTURE_DIR);
        if (!Files.isDirectory(dir))
            return false;
        try (Stream<Path> paths = Files.walk(dir)) {
            return paths.anyMatch(p -> p.toString().endsWith(".sav"));
        }
    }

    public static WorldSave getCurrentSave() {
        return currentSave;
    }

    public static WorldSave generateNewWorld(String name, boolean male, int race, int avatarIndex, ColorSet startingColorIdentity, DifficultyData diff, AdventureModes mode, int customDeckIndex, CardEdition starterEdition, long seed) {
        Forge.getLocalizer().loadAdventureBundle(Config.instance().getPlanePath(Config.instance().getSettingData().plane) + "languages/");
        currentSave.world.generateNew(seed);
        currentSave.pointOfInterestChanges.clear();
        currentSave.shopCatalog.clear();
        boolean chaos = mode == AdventureModes.Chaos;
        boolean custom = mode == AdventureModes.Custom;

        Deck starterDeck = Config.instance().starterDeck(startingColorIdentity, diff, mode, customDeckIndex, starterEdition);
        currentSave.player.create(name, starterDeck, male, race, avatarIndex, chaos, custom, diff, mode);

        currentSave.player.setWorldPosY((int) (currentSave.world.getData().playerStartPosY * currentSave.world.getData().height * currentSave.world.getTileSize()));
        currentSave.player.setWorldPosX((int) (currentSave.world.getData().playerStartPosX * currentSave.world.getData().width * currentSave.world.getTileSize()));
        currentSave.onLoadList.emit();
        AdventureExit.PROGRESS.startNew();
        return currentSave;
    }

    public boolean autoSave() {
        return save("auto save" + SaveLoadScene.instance().getSaveFileSuffix(), AUTO_SAVE_SLOT);
    }

    public boolean autoSaveBeforeBattle() {
        return save("auto save" + SaveLoadScene.instance().getSaveFileSuffix(), AUTO_SAVE_SLOT, false);
    }

    public boolean quickSave() {
        return save("quick save" + SaveLoadScene.instance().getSaveFileSuffix(), QUICK_SAVE_SLOT);
    }

    public boolean quickLoad() {
        return load(QUICK_SAVE_SLOT);
    }

    private void writeSaveSnapshot(
            Path destination,
            WorldSaveHeader saveHeader,
            SaveFileData mainData) throws IOException {

        File saveDir = destination.toAbsolutePath().getParent().toFile();
        if (!saveDir.exists() && !saveDir.mkdirs() && !saveDir.isDirectory()) {
            throw new IOException("Could not create save directory: " + saveDir);
        }

        File currentFile = destination.toFile();
        File backupFile = new File(currentFile.getPath().replace(".sav", ".old"));
        File tempFile = File.createTempFile("forge-save-", ".tmp", saveDir);
        boolean replaced = false;

        try {
            // Write to a separate file. Never expose a partially written .sav to the UI.
            try (FileOutputStream fos = new FileOutputStream(tempFile);
                 DeflaterOutputStream def = new DeflaterOutputStream(fos);
                 ObjectOutputStream oos = new ObjectOutputStream(def)) {
                oos.writeObject(saveHeader);
                oos.writeObject(mainData);
            }

            // Verify the completed compressed stream before replacing the current save.
            validateSaveFile(tempFile);

            // Keep the last known-good save as a recovery copy. Copying does not make
            // the live .sav disappear while the new save is being prepared.
            if (currentFile.isFile()) {
                Files.copy(currentFile.toPath(), backupFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }

            try {
                Files.move(tempFile.toPath(), currentFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                // Some filesystems do not support atomic rename. The source is still
                // a fully written and validated file, so use the best available move.
                Files.move(tempFile.toPath(), currentFile.toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            }
            replaced = true;
        } finally {
            if (tempFile.exists() && !tempFile.delete()) {
                System.err.println("Could not delete temporary save: " + tempFile);
            }
            // If replacement failed, currentFile was never intentionally deleted or
            // renamed. Leave the .old recovery copy in place for manual recovery.
            if (!replaced && backupFile.exists()) {
                System.err.println("Save replacement failed; recovery copy retained: " + backupFile);
            }
        }
    }

    private void validateSaveFile(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file);
             InflaterInputStream inflater = new InflaterInputStream(fis);
             ObjectInputStream in = new ObjectInputStream(inflater)) {
            Object headerObject;
            Object dataObject;
            try {
                headerObject = in.readObject();
                dataObject = in.readObject();
            } catch (ClassNotFoundException e) {
                throw new IOException("Could not validate save file: " + file, e);
            }

            if (!(headerObject instanceof WorldSaveHeader)
                    || !(dataObject instanceof SaveFileData)) {
                throw new IOException("Invalid save file contents: " + file);
            }

            // Reading the header decodes a native Pixmap; release it on this worker.
            ((WorldSaveHeader) headerObject).dispose();
        }
    }

    public boolean autoSaveAsync() {
        final int slot = AUTO_SAVE_SLOT;
        final String text =
                "auto save" + SaveLoadScene.instance().getSaveFileSuffix();

        final WorldSaveHeader saveHeader;
        final SaveFileData playerData;
        final SaveFileData worldStageData;
        final SaveFileData poiData;
        final SaveFileData shopData;
        final Map<String, byte[]> savedProgress;
        final Path destination = Paths.get(getSaveFile(slot));
        final long revision;
        final World.AsyncSaveSnapshot worldSnapshot;

        World.AsyncSaveSnapshot capturedWorld = null;
        try {
            // Capture all live game state on the calling thread. The world snapshot
            // copies the biome Pixmap and serializes the maps, but defers PNG encoding.
            header.name = text;
            captureOverworldPosition();
            playerData = currentSave.player.save();
            capturedWorld = currentSave.world.snapshotForAsyncSave();
            worldStageData = WorldStage.getInstance().save();
            poiData = currentSave.pointOfInterestChanges.save();
            shopData = currentSave.shopCatalog.save();

            String message = getExceptionMessage(playerData, worldStageData, poiData, shopData);
            if (!message.isEmpty()) {
                capturedWorld.dispose();
                finish(message);
                return false;
            }

            // Snapshot the header on the calling thread; the worker must not read
            // the live header or its native Pixmap.
            header.saveDate = new Date();
            saveHeader = header.snapshotForAsyncSave();
            worldSnapshot = capturedWorld;
            savedProgress = progressData(playerData, poiData, shopData);
            synchronized (SAVE_WRITE_LOCK) {
                revision = ++saveRevision;
            }
        } catch (Exception e) {
            if (capturedWorld != null) {
                capturedWorld.dispose();
            }
            e.printStackTrace();
            finish("Please check forge.log for errors.");
            return false;
        }

        // Only detached snapshots and serialized data cross onto the worker thread.
        try {
            SAVE_EXECUTOR.execute(() -> {
                String error = null;
                try {
                    // PNG encoding is the expensive part; do it off the UI/game thread.
                    SaveFileData worldData = worldSnapshot.encode();
                    String message = getExceptionMessage(
                            playerData, worldData, worldStageData, poiData);
                    if (!message.isEmpty()) {
                        throw new IOException(message);
                    }

                    SaveFileData mainData = new SaveFileData();
                    mainData.store("player", playerData);
                    mainData.store("world", worldData);
                    mainData.store("worldStage", worldStageData);
                    mainData.store("pointOfInterestChanges", poiData);
                    mainData.store("shopCatalog", shopData);

                    if (mainData.readString("IOException") != null) {
                        throw new IOException("Could not assemble save data.");
                    }

                    synchronized (SAVE_WRITE_LOCK) {
                        if (revision != saveRevision) {
                            return;
                        }
                        writeSaveSnapshot(destination, saveHeader, mainData);
                    }
                } catch (Exception e) {
                    e.printStackTrace();
                    error = "Please check forge.log for errors.";
                } finally {
                    // encode() normally consumes the Pixmap; dispose() is also safe
                    // if encoding failed before consuming it.
                    worldSnapshot.dispose();
                }

                final String result = error;
                Gdx.app.postRunnable(() -> {
                    synchronized (SAVE_WRITE_LOCK) {
                        if (revision != saveRevision || !destination.equals(Paths.get(getSaveFile(slot)))) {
                            return;
                        }
                    }
                    if (result == null) {
                        AdventureExit.PROGRESS.checkpoint(saveHeader.saveDate.getTime(), savedProgress);
                        Config.instance().getSettingData().lastActiveSave =
                                WorldSave.filename(slot);
                        Config.instance().saveSettings();
                    }
                    finish(result);
                });
            });
        } catch (RuntimeException e) {
            // For example, the executor may reject the task during shutdown.
            worldSnapshot.dispose();
            e.printStackTrace();
            finish("Please check forge.log for errors.");
            return false;
        }

        // Means the save was queued, not that disk writing has finished.
        return true;
    }

    public boolean save(String text, int currentSlot) {
        return save(text, currentSlot, true);
    }

    private static void captureOverworldPosition() {
        // Interior and menu scenes already have the overworld position from WorldStage.leave().
        if (Forge.getCurrentScene() instanceof GameScene) {
            WorldStage.getInstance().getPlayerSprite().storePos();
        }
    }

    private boolean save(String text, int currentSlot, boolean announceErrors) {
        String oldName = header.name;
        Date oldDate = header.saveDate;
        Map<String, byte[]> savedProgress;
        header.name = text;
        try {
            captureOverworldPosition();
            SaveFileData player = currentSave.player.save();
            SaveFileData world = currentSave.world.save();
            SaveFileData worldStage = WorldStage.getInstance().save();
            SaveFileData poiChanges = currentSave.pointOfInterestChanges.save();
            SaveFileData shopCatalog = currentSave.shopCatalog.save();
            String message = getExceptionMessage(player, world, worldStage, poiChanges, shopCatalog);
            if (!message.isEmpty()) throw new IOException(message);

            SaveFileData mainData = new SaveFileData();
            mainData.store("player", player);
            mainData.store("world", world);
            mainData.store("worldStage", worldStage);
            mainData.store("pointOfInterestChanges", poiChanges);
            mainData.store("shopCatalog", shopCatalog);
            message = getExceptionMessage(mainData);
            if (!message.isEmpty()) throw new IOException(message);
            savedProgress = progressData(player, poiChanges, shopCatalog);

            header.saveDate = new Date();
            awaitVersionBackup();
            synchronized (SAVE_WRITE_LOCK) {
                AdventureSaveFile.write(Paths.get(getSaveFile(currentSlot)), stream -> {
                    try (ObjectOutputStream oos = new ObjectOutputStream(new DeflaterOutputStream(stream))) {
                        oos.writeObject(header);
                        oos.writeObject(mainData);
                    }
                });
                saveRevision++;
            }
        } catch (IOException | RuntimeException e) {
            header.name = oldName;
            header.saveDate = oldDate;
            AdventureExit.PROGRESS.markChanged();
            e.printStackTrace();
            finish(announceErrors ? Forge.getLocalizer().getMessage("lblAdventureSaveFailed") : null);
            return false;
        }

        AdventureExit.PROGRESS.checkpoint(header.saveDate.getTime(), savedProgress);
        Config.instance().getSettingData().lastActiveSave = WorldSave.filename(currentSlot);
        try {
            Config.instance().saveSettings();
        } catch (RuntimeException e) {
            // The checkpoint is already usable from the Load menu.
            org.tinylog.Logger.error(e, "Adventure save succeeded but the last active slot could not be written to settings");
        }
        finish(null);
        return true;
    }

    /** Compare persistent player/location data only on save/load or an attempted departure, never per frame. */
    public Map<String, byte[]> captureProgress() {
        SaveFileData playerData = player.save();
        SaveFileData changes = pointOfInterestChanges.save();
        SaveFileData shops = shopCatalog.save();
        if (!getExceptionMessage(playerData, changes, shops).isEmpty())
            throw new IllegalStateException("Could not compare Adventure progress");
        return progressData(playerData, changes, shops);
    }

    private static Map<String, byte[]> progressData(SaveFileData playerData, SaveFileData changes, SaveFileData shops) {
        Map<String, byte[]> state = new HashMap<>();
        playerData.forEach((key, bytes) -> state.put("player/" + key, bytes));
        changes.forEach((key, bytes) -> state.put("locations/" + key, bytes));
        shops.forEach((key, bytes) -> state.put("shops/" + key, bytes));
        return state;
    }

    private void finish(String errors) {
        if (errors != null)
            announceError(errors);
    }

    public String getExceptionMessage(SaveFileData... datas) {
        StringBuilder message = new StringBuilder();

        for (SaveFileData data : datas) {
          String s = data.readString("IOException");
          if (s != null)
              message.append(s).append("\n");
        }

        return message.toString();
    }

    private void announceError(String message) {
        currentSave.player.getCurrentGameStage().setExtraAnnouncement("Error Saving File!\n" + message);
    }

    public void clearChanges() {
        pointOfInterestChanges.clear();
        shopCatalog.clear();
    }

    public void clearBookmarks() {
        for (PointOfInterest poi : currentSave.world.getAllPointOfInterest()) {
            if (poi == null)
                continue;
            PointOfInterestMapSprite mapSprite = WorldStage.getInstance().getMapSprite(poi);
            if (mapSprite != null)
                mapSprite.setBookmarked(false, poi);
            PointOfInterestChanges p = pointOfInterestChanges.get(poi.getID());
            if (p == null)
                continue;
            p.setIsBookmarked(false);
            p.save();
        }
        MapViewScene.instance().clearBookMarks();
    }

    // prevent spam of preview if user repeatedly/accidentally reopen scene that request previews
    public static void requestPreview() {
        requestPreview(false);
    }

    /**
     * @param force skip the cooldown, for a caller that uses the preview right away (quick save)
     */
    public static void requestPreview(final boolean force) {
        final long currentTimestamp = TimeUtils.millis();
        final PreviewAction action = previewAction(GuiBase.getInterface().isGuiThread(),
                currentTimestamp, lastPreviewTimestamp, force);
        if (action == PreviewAction.SKIP) {
            return;
        }
        lastPreviewTimestamp = currentTimestamp;
        if (action == PreviewAction.NOW) {
            currentSave.header.createPreview();
            return;
        }
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                currentSave.header.createPreview();
            }
        });
    }

    enum PreviewAction { SKIP, NOW, LATER }

    static PreviewAction previewAction(final boolean onGlThread, final long now, final long last, final boolean force) {
        // If 800ms has not passed since the last generation, skip
        if (!force && now - last < COOLDOWN_WINDOW_MS) {
            return PreviewAction.SKIP;
        }
        // On the GL thread the capture has to happen now. Queued, it runs after the frame that already shows the next
        // scene (the menu) was swapped, and what the back buffer holds then depends on the driver: the frame before
        // (the world) or the frame just drawn (the menu). Input is handled before the frame is drawn, so now the back
        // buffer still holds a world frame. Other threads cannot read the GL buffer at all and have to queue.
        return onGlThread ? PreviewAction.NOW : PreviewAction.LATER;
    }

    public static void dispose() {
        Forge.safeDispose(currentSave.world);
    }
}
