package com.sunnysuperman.mountain.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.lang.utils.Jsons;

class ExportJobTest {
    @Test
    void advancesProgressAndPreservesTimestampFieldsInJson() {
        GenericExportJob job = GenericExportJob.of("reports", Map.of("limit", 10), "operator");
        assertNotNull(job.getCreatedDate());
        assertEquals(job.getCreatedDate(), job.getUpdatedDate());
        assertEquals(64, job.getSecret().length());
        job.start();
        assertEquals(ExportState.ING, job.getState());
        assertTrue(job.updateProgress(20));
        assertFalse(job.updateProgress(10));
        assertTrue(job.updateProgress(200));
        assertEquals((byte) 99, job.getProgress());
        job.updateAsSuccess("/report.xlsx");
        assertEquals(ExportState.SUCCESS, job.getState());
        assertEquals((byte) 100, job.getProgress());
        GenericExportJob restored = Jsons.read(Jsons.write(job), GenericExportJob.class);
        assertEquals(job.getCreatedDate(), restored.getCreatedDate());
        assertEquals(job.getUpdatedDate(), restored.getUpdatedDate());
        assertEquals("/report.xlsx", restored.getOutputUrl());
    }

    @Test
    void retainsStringParametersAndRemovesSecretsFromTheView() {
        GenericExportJob job = GenericExportJob.of("reports", "literal", "operator");
        assertEquals("literal", job.readParams(String.class));
        assertNull(job.readParams(null));
        job.updateAsError("failed");
        assertEquals(ExportState.ERROR, job.getState());
        assertEquals("failed", job.getErrorMsg());
        job.forView();
        assertNull(job.getSecret());
        assertNull(job.getCreatedDate());
        assertNull(GenericExportJob.of("reports", null, "operator").getParams());
    }
}
