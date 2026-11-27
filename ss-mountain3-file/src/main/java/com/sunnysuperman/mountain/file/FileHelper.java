package com.sunnysuperman.mountain.file;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;

import com.sunnysuperman.mountain.lang.exception.Exceptions;
import com.sunnysuperman.mountain.lang.utils.IOUtil;
import com.sunnysuperman.mountain.lang.utils.Str;

import jakarta.annotation.PostConstruct;

public class FileHelper {
    private static final Logger LOG = LoggerFactory.getLogger(FileHelper.class);

    private FileProperties fileProperties;

    private Environment environment;

    private String tmpDir;

    public FileHelper(FileProperties fileProperties, Environment environment) {
        super();
        this.fileProperties = fileProperties;
        this.environment = environment;
    }

    @PostConstruct
    public void init() {
        LOG.info(">>>[ss-mountain-file] Initializing temporary files");
        tmpDir = fileProperties.getTmpDir();
        if (Str.isEmpty(tmpDir)) {
            tmpDir = environment.getProperty("spring.servlet.multipart.location");
        }
        if (Str.isEmpty(tmpDir)) {
            tmpDir = System.getProperty("java.io.tmpdir");
        }
        if (Str.isEmpty(tmpDir)) {
            throw Exceptions.wrapRuntimeException("file.tmpDir is empty");
        }
        LOG.info(">>>[ss-mountain-file] Initialized temporary directory: {}", tmpDir);
    }

    public File createTmpFile(String extension) throws IOException {
        return makeTmpFile(false, extension);
    }

    public File createTmpDir() throws IOException {
        return makeTmpFile(true, null);
    }

    public String getFileExtension(String fileName) {
        return IOUtil.getFileExtension(fileName);
    }

    private File makeTmpFile(boolean isDir, String extension) throws IOException {
        if (extension != null && (extension.indexOf('/') >= 0 || extension.indexOf('\\') >= 0)) {
            throw new IllegalArgumentException("File extension must not contain a path separator");
        }
        LocalDate date = LocalDate.now(ZoneId.systemDefault());
        Path directory = Path.of(tmpDir, Integer.toString(date.getYear()), Integer.toString(date.getMonthValue()),
                Integer.toString(date.getDayOfMonth()));
        Files.createDirectories(directory);
        String suffix = Str.isEmpty(extension) ? "" : "." + extension;
        Path path = isDir ? Files.createTempDirectory(directory, "mountain3-")
                : Files.createTempFile(directory, "mountain3-", suffix);
        return path.toFile();
    }
}
