package com.github.lordzintick.util;

import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import freemarker.template.TemplateExceptionHandler;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class TemplateRenderer {
    private static Configuration FTL = createConfig();

    private static Configuration createConfig() {
        Configuration cfg = new Configuration(Configuration.VERSION_2_3_23);
        cfg.setClassForTemplateLoading(TemplateRenderer.class, "/templates");
        cfg.setDefaultEncoding(StandardCharsets.UTF_8.name());
        cfg.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        return cfg;
    }

    public static void renderToFile(String templateName, Map<String, Object> model, Path output) throws IOException, TemplateException {
        Files.createDirectories(output.getParent());
        Template template = FTL.getTemplate(templateName);
        try (Writer writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            template.process(model, writer);
        }
    }
}
