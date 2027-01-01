package com.bwxor.piejfx.service;

import com.bwxor.piejfx.state.FolderTreeViewState;
import com.bwxor.piejfx.state.ServiceState;
import javafx.application.Platform;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static java.nio.file.StandardWatchEventKinds.*;

/**
 * Watches the currently opened folder and all of its subfolders for entries being created or
 * deleted. Events are received on a background thread; once a burst of changes settles, the
 * folder tree is refreshed on the JavaFX thread. Nothing is refreshed while no folder is opened,
 * or when the opened folder is no longer the one being watched.
 */
public class DirWatcher {
    // Heavy or generated folders that are not watched (they still show up in the tree).
    private static final Set<String> IGNORED_DIRS = Set.of("node_modules", "target", "build", "out", ".git", ".gradle");

    // Events closer together than this are merged into a single refresh.
    private static final long QUIET_PERIOD_MILLIS = 200;

    private Thread worker;
    private WatchService watchService;

    /**
     * Starts watching {@code folder}, stopping any previous watch first.
     */
    public synchronized void watch(File folder) {
        stop();

        try {
            WatchService ws = FileSystems.getDefault().newWatchService();
            Path root = normalize(folder);

            watchService = ws;
            worker = new Thread(() -> run(root, ws), "dir-watcher");
            worker.setDaemon(true);
            worker.start();
        } catch (IOException e) {
            // Best effort: without a watch the tree simply isn't refreshed automatically.
        }
    }

    /**
     * Stops watching. Safe to call when nothing is being watched.
     */
    public synchronized void stop() {
        if (worker != null) {
            worker.interrupt();
            worker = null;
        }

        if (watchService != null) {
            try {
                watchService.close();
            } catch (IOException ignored) {
            }
            watchService = null;
        }
    }

    private void run(Path root, WatchService ws) {
        Map<WatchKey, Path> dirs = new HashMap<>();

        try {
            registerTree(root, ws, dirs);
            scheduleRefresh(root); // catch anything created between building the tree and registering

            while (true) {
                boolean changed = process(ws.take(), ws, dirs);

                // Coalesce a burst of events (e.g. copying a folder) into one refresh.
                WatchKey next;
                while ((next = ws.poll(QUIET_PERIOD_MILLIS, TimeUnit.MILLISECONDS)) != null) {
                    changed |= process(next, ws, dirs);
                }

                if (changed) {
                    scheduleRefresh(root);
                }
            }
        } catch (IOException | InterruptedException | ClosedWatchServiceException e) {
            // Root unreadable, stopped, or switched to another folder.
        }
    }

    /**
     * Handles the events of one key. Returns true if the event batch changed the folder's contents.
     */
    private boolean process(WatchKey key, WatchService ws, Map<WatchKey, Path> dirs) {
        Path dir = dirs.get(key);
        boolean changed = false;

        for (WatchEvent<?> event : key.pollEvents()) {
            changed = true;

            if (event.kind() == OVERFLOW || dir == null) {
                continue;
            }

            Path child = dir.resolve((Path) event.context());

            // A new subfolder needs its own watch (and everything already inside it).
            if (event.kind() == ENTRY_CREATE && Files.isDirectory(child, LinkOption.NOFOLLOW_LINKS) && !isIgnored(child)) {
                try {
                    registerTree(child, ws, dirs);
                } catch (IOException ignored) {
                    // Folder vanished again; the next event will correct things.
                }
            }
        }

        if (!key.reset()) {
            dirs.remove(key);
        }

        return changed;
    }

    private static void registerTree(Path start, WatchService ws, Map<WatchKey, Path> dirs) throws IOException {
        Files.walkFileTree(start, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!dir.equals(start) && isIgnored(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }

                try {
                    dirs.put(dir.register(ws, ENTRY_CREATE, ENTRY_DELETE), dir);
                } catch (IOException ignored) {
                    // Directory disappeared while walking; skip it.
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException exc) {
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /**
     * Runs on the JavaFX thread. Refreshes only if a folder is still opened and it is the watched one.
     */
    private static void scheduleRefresh(Path root) {
        Platform.runLater(() -> {
            File opened = FolderTreeViewState.instance.getOpenedFolder();

            if (opened == null || !normalize(opened).equals(root)) {
                return;
            }

            ServiceState.instance.getFolderTreeViewService().refreshFolderTreeView();
        });
    }

    private static boolean isIgnored(Path dir) {
        Path name = dir.getFileName();
        return name != null && IGNORED_DIRS.contains(name.toString());
    }

    private static Path normalize(File file) {
        return file.toPath().toAbsolutePath().normalize();
    }
}
