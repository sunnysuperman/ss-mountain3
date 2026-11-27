package com.sunnysuperman.mountain.file;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.env.StandardEnvironment;

class FileHelperTest {
    @TempDir
    Path directory;

    @Test
    void atomicallyCreatesUniqueFilesInsideTheConfiguredDirectory() throws IOException {
        FileHelper helper = helper();
        Path first = helper.createTmpFile("xlsx").toPath();
        Path second = helper.createTmpFile("xlsx").toPath();
        assertTrue(Files.isRegularFile(first));
        assertTrue(first.startsWith(directory));
        assertTrue(first.getFileName().toString().endsWith(".xlsx"));
        assertNotEquals(first, second);
        assertEquals(0, Files.size(first));
    }

    @Test
    void createsDirectoriesAndFilesWithoutAnExtension() throws IOException {
        FileHelper helper = helper();
        assertTrue(helper.createTmpDir().isDirectory());
        assertTrue(helper.createTmpFile(null).isFile());
        assertEquals("csv", helper.getFileExtension("report.csv"));
    }

    @Test
    void rejectsPathSeparatorsInExtensions() {
        FileHelper helper = helper();
        assertThrows(IllegalArgumentException.class, () -> helper.createTmpFile("../../outside"));
        assertThrows(IllegalArgumentException.class, () -> helper.createTmpFile("..\\outside"));
    }

    private FileHelper helper() {
        FileProperties properties = new FileProperties();
        properties.setTmpDir(directory.toString());
        FileHelper helper = new FileHelper(properties, new StandardEnvironment());
        helper.init();
        return helper;
    }
}
