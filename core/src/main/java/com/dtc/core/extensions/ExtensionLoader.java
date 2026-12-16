package com.dtc.core.extensions;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.api.annotations.Nullable;
import com.dtc.core.bootstrap.config.ExtensionDescriptorLoader;
import com.dtc.core.extensions.model.ExtensionEvent;
import com.dtc.core.extensions.model.ExtensionMetadata;

/**
 * 扩展加载器：扫描扩展目录，从 {@code extension.yml} / {@code extension.yaml} 读取元数据。
 */
public class ExtensionLoader {

    private static final Logger log = LoggerFactory.getLogger(ExtensionLoader.class);
    private static final String DISABLED_FILE = "DISABLED";

    @NotNull
    public Collection<ExtensionEvent> loadExtensions(@NotNull Path extensionsFolder) {
        List<ExtensionEvent> events = new ArrayList<>();

        if (!Files.exists(extensionsFolder)) {
            log.warn("Extensions folder does not exist: {}", extensionsFolder);
            return events;
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(extensionsFolder)) {
            for (Path extensionFolder : stream) {
                if (Files.isDirectory(extensionFolder)) {
                    ExtensionEvent event = loadSingleExtension(extensionFolder);
                    if (event != null) {
                        events.add(event);
                    }
                }
            }
        } catch (IOException e) {
            log.error("Failed to scan extensions folder: {}", extensionsFolder, e);
        }

        return events;
    }

    @Nullable
    public ExtensionEvent loadSingleExtension(@NotNull Path extensionFolder) {
        try {
            boolean disabledByFile = Files.exists(extensionFolder.resolve(DISABLED_FILE));

            ExtensionMetadata metadata = ExtensionDescriptorLoader.load(extensionFolder);
            if (metadata == null) {
                log.warn("Failed to read extension descriptor from: {}", extensionFolder);
                return null;
            }

            String folderName = extensionFolder.getFileName().toString();
            if (!folderName.equals(metadata.getId())) {
                log.warn("Extension folder name '{}' does not match extension ID '{}'", folderName, metadata.getId());
                return null;
            }

            boolean enabled = metadata.isEnabled();
            if (disabledByFile) {
                log.info("Extension '{}' is disabled by DISABLED file", metadata.getId());
                enabled = false;
            } else if (!enabled) {
                log.info("Extension '{}' is disabled by configuration (enabled=false)", metadata.getId());
            }

            if (!enabled) {
                return null;
            }

            return new ExtensionEvent(ExtensionEvent.Change.ENABLE, metadata, extensionFolder);

        } catch (Exception e) {
            log.error("Failed to load extension from: {}", extensionFolder, e);
            return null;
        }
    }
}
