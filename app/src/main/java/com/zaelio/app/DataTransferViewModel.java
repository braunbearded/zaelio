package com.zaelio.app;

import android.app.Application;
import android.net.Uri;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class DataTransferViewModel extends AndroidViewModel {
    static final int MAX_IMPORT_BYTES = 16 * 1024 * 1024;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean();
    private final MutableLiveData<Result> result = new MutableLiveData<>();

    public DataTransferViewModel(Application application) {
        super(application);
    }

    LiveData<Result> result() {
        return result;
    }

    boolean isBusy() {
        return busy.get();
    }

    boolean start(Uri uri, boolean importing, int mode, String importedTrackerName) {
        if (!busy.compareAndSet(false, true)) return false;
        worker.execute(() -> {
            int count = 0;
            String error = null;
            try (TrackingDatabase db = new TrackingDatabase(getApplication())) {
                if (importing) {
                    try (InputStream in = getApplication().getContentResolver().openInputStream(uri)) {
                        String json = readAll(in);
                        count = mode == 1 ? BackupJsonRepository.importTrackers(db, json, importedTrackerName)
                                : mode == 2 ? BackupJsonRepository.importSessions(db, json)
                                : BackupJsonRepository.importAll(db, json, importedTrackerName);
                    }
                } else {
                    String json = mode == 1 ? BackupJsonRepository.exportTrackers(db)
                            : mode == 2 ? BackupJsonRepository.exportSessions(db) : BackupJsonRepository.exportAll(db);
                    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                    if (bytes.length > MAX_IMPORT_BYTES) {
                        throw new IOException("Export ist größer als 16 MiB. Wähle einen kleineren Übertragungsumfang.");
                    }
                    try (OutputStream out = getApplication().getContentResolver().openOutputStream(uri, "wt")) {
                        if (out == null) throw new IOException("Datei konnte nicht geöffnet werden");
                        out.write(bytes);
                    }
                }
            } catch (Exception e) {
                error = e instanceof android.database.sqlite.SQLiteBlobTooBigException
                        ? "Ein gespeicherter Text ist für Android zu groß. Deine Daten wurden nicht verändert."
                        : e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            }
            result.postValue(new Result(importing, mode, count, error));
        });
        return true;
    }

    void consumeResult() {
        result.setValue(null);
        busy.set(false);
    }

    @Override
    protected void onCleared() {
        // Finish an in-flight transaction/write; the worker owns no Activity or UI database.
        worker.shutdown();
    }

    static String readAll(InputStream in) throws IOException {
        if (in == null) throw new IOException("Datei konnte nicht geöffnet werden");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if (out.size() + read > MAX_IMPORT_BYTES) throw new IOException("JSON-Datei ist größer als 16 MiB");
            out.write(buffer, 0, read);
        }
        return out.toString("UTF-8");
    }

    static final class Result {
        final boolean importing;
        final int mode;
        final int count;
        final String error;

        Result(boolean importing, int mode, int count, String error) {
            this.importing = importing;
            this.mode = mode;
            this.count = count;
            this.error = error;
        }
    }
}
