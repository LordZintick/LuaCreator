package com.github.lordzintick.util;

import net.mcreator.io.UserFolderManager;
import net.mcreator.plugin.PluginLoader;
import net.mcreator.workspace.Workspace;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;

public final class FileUtil {
    private FileUtil() {}

    public static File getPluginFolder(Workspace workspace) {
        File folder = new File(workspace.getWorkspaceFolder(), ".luacreator");
        if (!folder.exists()) {
            try {
                Files.createDirectories(folder.toPath());
            } catch (IOException e) {
                throw new RuntimeException("An error occurred when creating plugin folder:", e);
            }
        }
        return folder;
    }

    public static File getScriptsFolder(Workspace workspace) {
        File folder = new File(getPluginFolder(workspace), "scripts");
        if (!folder.exists()) {
            try {
                Files.createDirectories(folder.toPath());
            } catch (IOException e) {
                throw new RuntimeException("An error occurred when creating scripts folder:", e);
            }
        }
        return folder;
    }

    public static String getScriptsPath(Workspace workspace) {
        return getScriptsFolder(workspace).getAbsolutePath().replace("\\", "/");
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

    public static ImageIcon scaleIcon(ImageIcon icon, double scale) {
        int newWidth = (int) Math.round(icon.getIconWidth() * scale);
        int newHeight = (int) Math.round(icon.getIconHeight() * scale);

        BufferedImage scaled = new BufferedImage(
                newWidth, newHeight, BufferedImage.TYPE_INT_ARGB
        );
        Graphics2D g2d = scaled.createGraphics();
        g2d.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
        );
        g2d.drawImage(icon.getImage(), 0, 0, newWidth, newHeight, null);
        g2d.dispose();

        return new ImageIcon(scaled);
    }

    private static final String TEMPLATE_DIR = "templates/textures/texturemaker";

    @Nullable
    public static BufferedImage getTemplateByName(String name) throws IOException {
        String fileName = name.endsWith(".png") ? name : name + ".png";

        File userTemplate = new File(UserFolderManager.getFileFromUserFolder(TEMPLATE_DIR), fileName);
        if (userTemplate.isFile()) return ImageIO.read(userTemplate);

        String resourcePath = TEMPLATE_DIR + "/" + fileName;
        try (InputStream in = PluginLoader.INSTANCE.getResourceAsStream(resourcePath)) {
            if (in != null) return ImageIO.read(in);
        }

        return null;
    }
}
