package dev.krivetka.client.util;

import dev.krivetka.client.KrivetkaClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/**
 * Native open/save dialogs (LWJGL tinyfd, bundled with Minecraft). The dialog runs on a worker thread
 * (except macOS) so the game keeps rendering; the result is delivered on the client thread.
 * If no dialog backend is available (e.g. no zenity on Linux) the callback receives null.
 */
public final class FileDialogs {
    private FileDialogs() {}
    private static volatile boolean open;

    public static boolean isOpen() { return open; }

    public static void openFile(String title, Path start, String[] patterns, String desc, Consumer<Path> result) {
        run(() -> {
            try (MemoryStack st = MemoryStack.stackPush()) {
                PointerBuffer pb = null;
                if (patterns != null && patterns.length > 0) {
                    pb = st.mallocPointer(patterns.length);
                    for (String p : patterns) pb.put(st.UTF8(p));
                    pb.flip();
                }
                String r = TinyFileDialogs.tinyfd_openFileDialog(title, start == null ? null : start.toAbsolutePath() + "/", pb, desc, false);
                return r == null ? null : Path.of(r);
            }
        }, result);
    }

    public static void saveFile(String title, Path suggested, String[] patterns, String desc, Consumer<Path> result) {
        run(() -> {
            try (MemoryStack st = MemoryStack.stackPush()) {
                PointerBuffer pb = null;
                if (patterns != null && patterns.length > 0) {
                    pb = st.mallocPointer(patterns.length);
                    for (String p : patterns) pb.put(st.UTF8(p));
                    pb.flip();
                }
                String r = TinyFileDialogs.tinyfd_saveFileDialog(title, suggested == null ? null : suggested.toAbsolutePath().toString(), pb, desc);
                return r == null ? null : Path.of(r);
            }
        }, result);
    }

    public static void selectFolder(String title, Path start, Consumer<Path> result) {
        run(() -> {
            String r = TinyFileDialogs.tinyfd_selectFolderDialog(title, start == null ? null : start.toAbsolutePath().toString());
            return r == null ? null : Path.of(r);
        }, result);
    }

    private interface Task { Path call() throws Exception; }

    private static void run(Task t, Consumer<Path> result) {
        if (open) return;
        open = true;
        Runnable body = () -> {
            Path p = null;
            try { p = t.call(); } catch (Throwable e) { KrivetkaClient.LOG.warn("File dialog failed: {}", e.toString()); }
            open = false;
            Path fp = p;
            MinecraftClient.getInstance().execute(() -> result.accept(fp));
        };
        if (Util.getOperatingSystem() == Util.OperatingSystem.OSX) body.run();
        else { Thread th = new Thread(body, "KRIVETKA-FileDialog"); th.setDaemon(true); th.start(); }
    }

    /** Ensures a directory exists and returns it. */
    public static Path dir(Path p) { try { Files.createDirectories(p); } catch (Exception ignored) { } return p; }
}
