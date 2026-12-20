package com.zaelio.app;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import android.widget.TextView;

import com.zaelio.app.theme.ThemeStore;
import com.zaelio.app.ui.AppUi;
import com.zaelio.app.ui.SettingsUi;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends FragmentActivity {
    private final ActivityResultLauncher<String[]> importDocument = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                pickingDocument = false;
                if (uri != null) startTransfer(uri, true);
                updateTransferButtons();
            });
    private final ActivityResultLauncher<String> exportDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                pickingDocument = false;
                if (uri != null) startTransfer(uri, false);
                updateTransferButtons();
            });

    private TrackingDatabase db;
    private ThemeStore theme;
    private AppUi ui;
    private HomeUi homeUi;
    private SettingsUi settingsUi;
    private TrackerFlowUi trackerFlowUi;
    private LinearLayout root;
    private int currentTab = 0;
    private int transferMode = 0;
    private boolean pickingDocument;
    private DataTransferViewModel transfer;
    private final List<Button> transferButtons = new ArrayList<>();
    private TextView transferStatus;
    private String currentScreen = "home";
    private long lastBackPressMs = 0;
    private Runnable currentBackAction;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(new ThemeStore(base).configuredContext(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        theme = new ThemeStore(this);
        Locale.setDefault(theme.locale());
        theme.applyNativeTheme(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ui = new AppUi(this, theme);
        db = new TrackingDatabase(this);
        settingsUi = new SettingsUi(this, theme, ui, this::refreshSettings, this::refreshHome);
        trackerFlowUi = new TrackerFlowUi(this, db, theme, ui, handler, () -> showHome(0), () -> showHome(1), this::setBackAction);
        homeUi = new HomeUi(this, db, theme, ui, trackerFlowUi::openSession, trackerFlowUi::editTracker, this::refreshHome);
        transfer = new ViewModelProvider(this,
                new ViewModelProvider.AndroidViewModelFactory(getApplication())).get(DataTransferViewModel.class);
        transfer.result().observe(this, result -> {
            if (result == null) return;
            transfer.consumeResult();
            updateTransferButtons();
            String message;
            if (result.error != null) {
                message = ui.t(result.importing ? "Import fehlgeschlagen: " : "Export fehlgeschlagen: ") + ui.t(result.error);
            } else if (result.importing) {
                message = ui.t("Import abgeschlossen (") + result.count + " " + ui.t(result.mode == 2 ? "Sessions" : "Tracker") + ")";
            } else {
                message = ui.t("Export gespeichert");
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            if (result.importing && result.error == null && ("transfer".equals(currentScreen)
                    || ("home".equals(currentScreen) && !trackerFlowUi.hasOpenScreen()))) refreshHome();
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (currentBackAction != null) {
                    currentBackAction.run();
                    return;
                }
                long now = System.currentTimeMillis();
                if (now - lastBackPressMs < 2000) {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    return;
                }
                lastBackPressMs = now;
                Toast.makeText(MainActivity.this, ui.t("Zum Beenden erneut Zurück drücken"), Toast.LENGTH_SHORT).show();
            }
        });
        try {
            db.getReadableDatabase();
        } catch (android.database.sqlite.SQLiteException e) {
            currentScreen = "database-error";
            base();
            LinearLayout body = ui.screenBody(root, "Datenbank konnte nicht geöffnet werden", null);
            body.addView(ui.bodyText(e.getMessage()));
            Button exit = ui.secondaryButton("Beenden");
            exit.setOnClickListener(v -> finish());
            body.addView(exit);
            return;
        }
        if (savedInstanceState != null) {
            currentTab = savedInstanceState.getInt("currentTab", 0);
            transferMode = savedInstanceState.getInt("transferMode", 0);
            pickingDocument = savedInstanceState.getBoolean("pickingDocument", false);
            currentScreen = savedInstanceState.getString("currentScreen", "home");
        }
        if (trackerFlowUi.restoreState(savedInstanceState)) return;
        switch (currentScreen) {
            case "transfer": showDataTransferScreen(); break;
            case "settings":
                showSettingsScreen();
                restoreScrollY(root, savedInstanceState.getInt("settingsScrollY", 0));
                break;
            case "about": showAboutScreen(); break;
            default: showHome(currentTab);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        trackerFlowUi.saveState(outState);
        outState.putInt("currentTab", currentTab);
        outState.putInt("transferMode", transferMode);
        outState.putBoolean("pickingDocument", pickingDocument);
        outState.putString("currentScreen", currentScreen);
        outState.putInt("settingsScrollY", "settings".equals(currentScreen) ? currentScrollY(root) : 0);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onPause() {
        trackerFlowUi.flushChanges();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (trackerFlowUi != null) {
            trackerFlowUi.flushChanges();
            trackerFlowUi.closeScreen();
        }
        handler.removeCallbacksAndMessages(null);
        if (db != null) {
            db.close();
        }
        super.onDestroy();
    }

    private void refreshHome() {
        showHome(currentTab);
    }

    private void refreshSettings() {
        if (!theme.nativeConfigurationMatches(this)) {
            recreate();
            return;
        }
        theme.applyNativeTheme(this);
        int scrollY = currentScrollY(root);
        ViewGroup parent = (ViewGroup) root.getParent();
        if (parent == null) {
            return;
        }

        LinearLayout oldRoot = root;
        LinearLayout newRoot = new LinearLayout(this);
        newRoot.setOrientation(LinearLayout.VERTICAL);
        newRoot.setBackgroundColor(theme.backgroundColor());
        ui.applyWindowInsets(newRoot);
        newRoot.setAlpha(0f);
        settingsUi.render(newRoot);
        parent.addView(newRoot, oldRoot.getLayoutParams());
        restoreScrollY(newRoot, scrollY);

        newRoot.animate().alpha(1f).setDuration(120).withEndAction(() -> {
            parent.removeView(oldRoot);
            root = newRoot;
        }).start();
    }

    private void setBackAction(Runnable backAction) {
        currentBackAction = backAction;
        lastBackPressMs = 0;
    }

    private View bottomNav(int selectedTab) {
        return ui.bottomNav(selectedTab == 0, v -> showHome(0), v -> showHome(1));
    }

    private Button floatingActionButton(int tab) {
        return ui.floatingActionButton(ui.t(tab == 0 ? "Neue Session" : "Neuen Tracker anlegen"), v -> {
            if (tab == 0) {
                trackerFlowUi.chooseTracker();
            } else {
                trackerFlowUi.createTracker();
            }
        });
    }

    private void base() {
        transferButtons.clear();
        transferStatus = null;
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.backgroundColor());
        ui.applyWindowInsets(root);
        setContentView(root);
    }

    private void showHome(int tab) {
        trackerFlowUi.closeScreen();
        currentScreen = "home";
        currentTab = tab;
        setBackAction(null);
        base();

        root.addView(ui.appBar("Zaelio", true, this::showOverflowMenu));

        FrameLayout content = new FrameLayout(this);
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(-1, 0, 1);
        root.addView(content, contentLp);

        FrameLayout body = new FrameLayout(this);
        content.addView(body, new FrameLayout.LayoutParams(-1, -1));

        try {
            if (tab == 0) homeUi.renderSessions(body);
            else homeUi.renderTrackers(body);
        } catch (android.database.sqlite.SQLiteBlobTooBigException e) {
            body.removeAllViews();
            ScrollView scroll = new ScrollView(this);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(ui.spaceL(), ui.spaceL(), ui.spaceL(), ui.floatingActionClearance());
            box.addView(ui.readErrorCard(() -> showHome(tab)));
            scroll.addView(box);
            body.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        }

        content.addView(floatingActionButton(tab));

        root.addView(bottomNav(tab));
    }

    private void showOverflowMenu(View anchor) {
        ui.showActionMenu("Menü",
                ui.action("Einstellungen", this::showSettingsScreen),
                ui.action("Daten übertragen", this::showDataTransferScreen),
                ui.action("Über die App", this::showAboutScreen));
    }

    private void showDataTransferScreen() {
        currentScreen = "transfer";
        setBackAction(this::refreshHome);
        base();
        LinearLayout box = ui.screenBody(root, "Daten übertragen", this::refreshHome);
        box.addView(transferCard("Vollständiges Backup", "Tracker und Sessions", 0));
        box.addView(transferCard("Nur Tracker", "Vorlagen ohne Session-Einträge", 1));
        box.addView(transferCard("Nur Sessions", "Gespeicherte Einträge", 2));
        box.addView(ui.bodyText(ui.t("JSON-Exporte sind unverschlüsselt. Bewahre sie an einem sicheren Ort auf.")));
        box.addView(ui.bodyText(ui.t("Import und Export sind auf 16 MiB pro Datei begrenzt. Wähle bei großen Beständen einen kleineren Übertragungsumfang.")));
        transferStatus = ui.bodyText(ui.t("Übertragung läuft …"));
        box.addView(transferStatus);
        updateTransferButtons();
    }

    private View transferCard(String title, String subtitle, int mode) {
        LinearLayout card = ui.contentCard();
        ui.addSectionHeader(card, title, subtitle);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button importButton = ui.secondaryButton("Importieren");
        Button exportButton = ui.primaryButton("Exportieren");
        transferButtons.add(importButton);
        transferButtons.add(exportButton);
        importButton.setOnClickListener(v -> chooseImportJson(mode));
        exportButton.setOnClickListener(v -> chooseExportJson(mode));
        row.addView(importButton, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams exportLp = new LinearLayout.LayoutParams(0, -2, 1);
        exportLp.leftMargin = ui.spaceS();
        row.addView(exportButton, exportLp);
        card.addView(row);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = ui.spaceM();
        card.setLayoutParams(lp);
        return card;
    }

    private void chooseImportJson(int mode) {
        if (!canChooseDocument()) return;
        transferMode = mode;
        pickingDocument = true;
        updateTransferButtons();
        importDocument.launch(new String[]{"application/json"});
    }

    private void chooseExportJson(int mode) {
        if (!canChooseDocument()) return;
        transferMode = mode;
        pickingDocument = true;
        updateTransferButtons();
        exportDocument.launch("zaelio-" + transferName(mode) + "-" + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".json");
    }

    private boolean canChooseDocument() {
        if (pickingDocument || transfer.isBusy()) {
            Toast.makeText(this, ui.t("Übertragung läuft …"), Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    private void startTransfer(Uri uri, boolean importing) {
        if (!transfer.start(uri, importing, transferMode, ui.t("Importierter Tracker"))) {
            Toast.makeText(this, ui.t("Übertragung läuft …"), Toast.LENGTH_SHORT).show();
        }
    }

    private void updateTransferButtons() {
        for (Button button : transferButtons) button.setEnabled(!pickingDocument && !transfer.isBusy());
        if (transferStatus != null) transferStatus.setVisibility(transfer.isBusy() ? View.VISIBLE : View.GONE);
    }

    private String transferName(int mode) {
        return mode == 1 ? "trackers" : mode == 2 ? "sessions" : "backup";
    }

    private void showSettingsScreen() {
        currentScreen = "settings";
        setBackAction(this::refreshHome);
        base();
        settingsUi.render(root);
    }

    private void restoreScrollY(View view, int scrollY) {
        ScrollView scrollView = firstScrollView(view);
        if (scrollView != null && scrollY > 0) {
            scrollView.post(() -> scrollView.scrollTo(0, scrollY));
        }
    }

    private int currentScrollY(View view) {
        ScrollView scrollView = firstScrollView(view);
        return scrollView == null ? 0 : scrollView.getScrollY();
    }

    private ScrollView firstScrollView(View view) {
        if (view instanceof ScrollView) {
            return (ScrollView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                ScrollView scrollView = firstScrollView(group.getChildAt(i));
                if (scrollView != null) {
                    return scrollView;
                }
            }
        }
        return null;
    }

    private void showAboutScreen() {
        currentScreen = "about";
        setBackAction(this::refreshHome);
        base();
        settingsUi.renderAbout(root);
    }

}
