package com.github.lordzintick.util;

import net.mcreator.workspace.Workspace;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

public final class FileUtil {
    private FileUtil() {}

    public static File getPluginFolder(Workspace workspace) {
        return new File(workspace.getWorkspaceFolder(), ".luacreator");
    }

    public static File getScriptsFolder(Workspace workspace) {
        return new File(getPluginFolder(workspace), "scripts");
    }

    public static BufferedImage getImageResource(String path) {
        String normalized = path.startsWith("/") ? path : "/" + path;

        try (InputStream in = FileUtil.class.getResourceAsStream(normalized)) {
            if (in == null)
                throw new IllegalArgumentException("Resource not found in classpath: " + normalized);

            BufferedImage image = ImageIO.read(in);

            if (image == null)
                throw new IOException("Decoding error: " + normalized);

            return image;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load image: " + normalized, e);
        }
    }
}
