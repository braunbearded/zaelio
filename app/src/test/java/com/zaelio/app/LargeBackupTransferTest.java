package com.zaelio.app;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.content.Context;
import android.net.Uri;
import android.os.Looper;
import androidx.test.core.app.ApplicationProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public class LargeBackupTransferTest {
    private Context context;
    private TrackingDatabase db;
    private DataTransferViewModel transfer;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase("tracking.sqlite");
        db = new TrackingDatabase(context);
        transfer = new DataTransferViewModel((Application) context);
    }

    @After
    public void tearDown() {
        transfer.onCleared();
        db.close();
        context.deleteDatabase("tracking.sqlite");
    }

    @Test
    public void largeOwnBackupExceedsReaderLimitAndWorkerMustRejectItBeforeWriting() throws Exception {
        Tracker tracker = db.trackers().get(0);
        FieldDefinition field = tracker.fields.get(2);
        android.database.sqlite.SQLiteDatabase sql = db.getWritableDatabase();
        String text = "x".repeat(850_000);
        sql.beginTransaction();
        try {
            for (int i = 1; i <= 20; i++) {
                sql.execSQL("INSERT INTO sessions(id,trackerId,createdAt,updatedAt) VALUES(?,?,1,2)", new Object[]{i, tracker.id});
                sql.execSQL("INSERT INTO field_records(sessionId,trackerId,fieldId,fieldKey,valuesJson,createdAt,updatedAt) VALUES(?,?,?,?,?,1,2)",
                        new Object[]{i, tracker.id, field.id, field.key, JsonUtil.stringify(java.util.Collections.singletonMap(field.key, text))});
            }
            sql.setTransactionSuccessful();
        } finally { sql.endTransaction(); }
        byte[] oversized = BackupJsonRepository.exportAll(db).getBytes(StandardCharsets.UTF_8);
        assertTrue(oversized.length > DataTransferViewModel.MAX_IMPORT_BYTES);
        assertThrows(IOException.class, () -> DataTransferViewModel.readAll(new ByteArrayInputStream(oversized)));
        Uri uri = Uri.parse("content://test/large-backup.json");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        shadowOf(context.getContentResolver()).registerOutputStream(uri, output);
        long baseline = usedHeap();
        long observedPeak = baseline;
        long started = System.nanoTime();
        assertTrue(transfer.start(uri, false, 0, "Imported"));
        while (transfer.result().getValue() == null && System.nanoTime() - started < 15_000_000_000L) {
            observedPeak = Math.max(observedPeak, usedHeap());
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(5);
        }
        assertNotNull(transfer.result().getValue());
        System.out.printf(java.util.Locale.US, "LARGE_BACKUP_BENCH sessions=20 json_utf8_bytes=%d elapsed_ms=%.2f sampled_jvm_heap_growth_bytes=%d output_bytes=%d%n",
                oversized.length, (System.nanoTime() - started) / 1_000_000.0, observedPeak - baseline, output.size());
        assertNotNull(transfer.result().getValue().error);
        assertTrue(transfer.result().getValue().error.contains("16 MiB"));
        assertEquals(0, output.size());
        transfer.consumeResult();
        // The limit is inclusive and checks actual serialized UTF-8, not Java character count.
        int lastLength = text.length() - (oversized.length - DataTransferViewModel.MAX_IMPORT_BYTES);
        String unicode = "😀".repeat(lastLength / 4) + "x".repeat(lastLength % 4);
        sql.execSQL("UPDATE field_records SET valuesJson=? WHERE sessionId=20",
                new Object[]{JsonUtil.stringify(java.util.Collections.singletonMap(field.key, unicode))});
        assertTrue(transfer.start(uri, false, 0, "Imported"));
        awaitTransfer();
        assertNull(transfer.result().getValue().error);
        assertEquals(DataTransferViewModel.MAX_IMPORT_BYTES, output.size());
        assertEquals(20, BackupJsonRepository.importSessions(db,
                DataTransferViewModel.readAll(new ByteArrayInputStream(output.toByteArray()))));
        output.reset();
        transfer.consumeResult();
        // Smaller transfer scope stays exportable and can round-trip through the same bounded reader.
        assertTrue(transfer.start(uri, false, 1, "Imported"));
        awaitTransfer();
        assertNull(transfer.result().getValue().error);
        assertEquals(1, BackupJsonRepository.importTrackers(db,
                DataTransferViewModel.readAll(new ByteArrayInputStream(output.toByteArray()))));
        assertEquals(40, db.sessions().size());
    }

    private void awaitTransfer() throws Exception {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (transfer.result().getValue() == null && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle();
            Thread.sleep(5);
        }
        assertNotNull(transfer.result().getValue());
    }

    private long usedHeap() { return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory(); }
}
