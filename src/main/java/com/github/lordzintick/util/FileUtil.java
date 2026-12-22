package com.github.lordzintick.util;

import net.mcreator.io.UserFolderManager;
import net.mcreator.plugin.PluginLoader;
import net.mcreator.workspace.Workspace;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.annotation.Nullable;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FileUtil {
    private static final Logger LOG = LogManager.getLogger("File Utilities");
    private FileUtil() {}


    private static final Pattern SCRIPT_TEMPLATE_NAME_PATTERN = Pattern.compile("^\\s*--\\s*@templatename\\s+(.+?)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final String TEMPLATE_DIR = "templates/textures/texturemaker";

    private static final HashMap<String, BufferedImage> IMAGE_CACHE = new HashMap<>();
    public static final HashMap<String, String> SCRIPT_TEMPLATES = new HashMap<>();


    public static void updateScriptTemplates() {
        SCRIPT_TEMPLATES.putAll(listScriptTemplates());
    }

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

        if (IMAGE_CACHE.containsKey(normalized)) return IMAGE_CACHE.get(normalized);

        try (InputStream in = FileUtil.class.getResourceAsStream(normalized)) {
            if (in == null)
                throw new IllegalArgumentException("Resource not found in classpath: " + normalized);

            BufferedImage image = ImageIO.read(in);

            if (image == null)
                throw new IOException("Decoding error: " + normalized);

            IMAGE_CACHE.put(normalized, image);
            return image;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load image: " + normalized, e);
        }
    }

    public static ImageIcon scaleIcon(ImageIcon icon, double scale) {
        int newWidth = (int) Math.round(icon.getIconWidth() * scale);
        int newHeight = (int) Math.round(icon.getIconHeight() * scale);

        BufferedImage scaled = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g2d = scaled.createGraphics();
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        g2d.drawImage(icon.getImage(), 0, 0, newWidth, newHeight, null);
        g2d.dispose();

        return new ImageIcon(scaled);
    }

    @Nullable
    public static BufferedImage getTemplateByName(String name) throws IOException {
        String fileName = name.endsWith(".png") ? name : name + ".png";
        LOG.debug("Finding template \"{}\"", fileName);

        File userTemplate = new File(UserFolderManager.getFileFromUserFolder(TEMPLATE_DIR), fileName);
        if (userTemplate.isFile() && userTemplate.exists()) {
            LOG.debug("Loading user template at \"{}\"", userTemplate.getAbsolutePath());
            return ImageIO.read(userTemplate);
        }

        String resourcePath = TEMPLATE_DIR + "/" + fileName;
        try (InputStream in = PluginLoader.INSTANCE.getResourceAsStream(resourcePath)) {
            if (in != null) {
                LOG.debug("Loading builtin template at \"{}\"", resourcePath);
                return ImageIO.read(in);
            }
        }

        return null;
    }

    public static Path getUserHome() {
        return UserFolderManager.getFileFromUserFolder(".").toPath().normalize().toAbsolutePath();
    }

    public static File getUserScriptTemplatesFolder() {
        return getUserHome().resolve("templates", "lua_scripts").toFile();
    }

    public static String extractTemplateName(String content, String fallback) {
        try (BufferedReader reader = new BufferedReader(new StringReader(content))) {
            String line;
            int linesChecked = 0;

            while ((line = reader.readLine()) != null && linesChecked < 15) {
                linesChecked++;
                Matcher matcher = SCRIPT_TEMPLATE_NAME_PATTERN.matcher(line);
                if (matcher.matches()) {
                    return matcher.group(1);
                }
            }
        } catch (Exception _) {}

        if (fallback.toLowerCase().endsWith(".lua")) {
            return fallback.substring(0, fallback.length() - 4);
        }
        return fallback;
    }

    private static String removeTemplateName(String content) {
        return SCRIPT_TEMPLATE_NAME_PATTERN.matcher(content).replaceAll("");
    }

    public static Map<String, String> listScriptTemplates() {
        Map<String, String> templates = new HashMap<>();

        PluginLoader.INSTANCE.getResources("templates.lua_scripts", Pattern.compile(".*\\.lua$"))
                .forEach(name -> {
                    try (InputStream in = PluginLoader.INSTANCE.getResourceAsStream(name)) {
                        if (in != null) {
                            try (InputStreamReader reader = new InputStreamReader(in)) {
                                String content = reader.readAllAsString();
                                String templateName = extractTemplateName(content, name.substring(name.lastIndexOf('/') + 1));

                                templates.put(templateName, removeTemplateName(content));
                            }
                        }
                    } catch (IOException e) {
                        throw new RuntimeException("I/O Exception when reading template file: ", e);
                    }
                });

        File userTemplateFolder = getUserScriptTemplatesFolder();
        File[] userTemplates = userTemplateFolder.listFiles();

        if (!userTemplateFolder.isDirectory() || userTemplates == null) return Map.of();

        for (File template : userTemplates) {
            try (FileReader reader = new FileReader(template)) {
                String content = reader.readAllAsString();

                templates.put(extractTemplateName(content, template.getName()), removeTemplateName(content));
            } catch (IOException e) {
                throw new RuntimeException("I/O Exception when reading user template file: ", e);
            }
        }

        return templates;
    }
}
