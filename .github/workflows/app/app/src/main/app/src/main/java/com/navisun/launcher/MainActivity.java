package com.navisun.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.TextUtils;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int SLOT_COUNT = 13;
    private static final int LEFT_START = 0;
    private static final int RIGHT_START = 4;
    private static final int BOTTOM_START = 8;
    private static final int REQ_PERM = 1;
    private static final String DIR_NAME = "Navisun";
    private static final String THEME_FILE = "tema.txt";

    private static final String[] DEFAULT_APPS = {
        "com.android.dialer", "com.android.music", "com.google.android.apps.maps", "com.android.camera2",
        "com.android.settings", "com.android.calendar", "com.android.gallery3d", "com.android.contacts",
        "com.android.music", "com.android.dialer", "com.google.android.apps.maps", "com.android.camera2",
        "com.android.settings"
    };

    private static final String DEFAULT_THEME =
            "# Navisun tema ayarları\n"
            + "# Renkleri #RRGGBB biçiminde yazın. Kaydettikten sonra uygulamayı yeniden açın.\n"
            + "kutu_dolgu=#141414\n"
            + "kutu_kenar=#E53935\n"
            + "yazi=#FFFFFF\n"
            + "# Tek kutu rengi: kutu1=#1565c0 (1 = sol üst kutu)\n"
            + "# Kutuya resim: kutu1.jpg dosyasını bu klasöre koyun\n"
            + "# Tek resim modu: sol.jpg (sol kare) ve sag.jpg (sağ kare) dosyalarını koyun\n";

    private final String[] slots = new String[SLOT_COUNT];
    private final View[] boxes = new View[SLOT_COUNT];
    private final ImageView[] photos = new ImageView[SLOT_COUNT];
    private final ImageView[] icons = new ImageView[SLOT_COUNT];
    private final TextView[] labels = new TextView[SLOT_COUNT];
    private final Map<String, String> theme = new HashMap<>();

    private final String[] panelNames = {"sol", "sag"};
    private final String[] panelTitles = {"Sol kare", "Sağ kare"};
    private final int[] panelStart = {LEFT_START, RIGHT_START};
    private final String[] panelModes = {"apps", "apps"};
    private final LinearLayout[] panelGrids = new LinearLayout[2];
    private final FrameLayout[] photoBoxes = new FrameLayout[2];
    private final ImageView[] panelPhotos = new ImageView[2];
    private final TextView[] panelHints = new TextView[2];
    private final TextView[] panelModeButtons = new TextView[2];

    private SharedPreferences prefs;
    private File dir;
    private boolean editMode = false;
    private TextView editButton;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        prefs = getSharedPreferences("navisun", MODE_PRIVATE);
        dir = new File(Environment.getExternalStorageDirectory(), DIR_NAME);

        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    android.Manifest.permission.READ_EXTERNAL_STORAGE,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_PERM);
        }

        ensureThemeFile();
        loadTheme();
        loadSlots();
        loadPanelModes();

        FrameLayout root = new FrameLayout(this);

        ImageView bg = new ImageView(this);
        bg.setImageResource(R.drawable.accord_bg);
        bg.setScaleType(ImageView.ScaleType.FIT_XY);
        root.addView(bg, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 0.19f));
        column.addView(buildMiddleRow(), new LinearLayout.LayoutParams(-1, 0, 0.49f));
        column.addView(buildBottomRow(), new LinearLayout.LayoutParams(-1, 0, 0.32f));
        root.addView(column, new FrameLayout.LayoutParams(-1, -1));

        editButton = makeText("Düzenle", 16, 0xFFFFFFFF);
        editButton.setPadding(dp(18), dp(8), dp(18), dp(8));
        editButton.setBackground(roundBox(0xCC0B0B0B, 0xFFB71C1C, 16));
        editButton.setOnClickListener(v -> toggleEdit());
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        elp.setMargins(0, dp(10), dp(16), 0);
        root.addView(editButton, elp);

        setContentView(root);
        applyPanelModes();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_PERM && results.length > 0
                && results[0] == PackageManager.PERMISSION_GRANTED) {
            recreate();
        }
    }

    private LinearLayout buildMiddleRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(buildPanel(0), new LinearLayout.LayoutParams(0, -1, 0.33f));
        row.addView(new AnalogClockView(this), new LinearLayout.LayoutParams(0, -1, 0.34f));
        row.addView(buildPanel(1), new LinearLayout.LayoutParams(0, -1, 0.33f));
        return row;
    }

    private FrameLayout buildPanel(int p) {
        FrameLayout panel = new FrameLayout(this);
        panel.setPadding(dp(8), dp(8), dp(8), dp(8));

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int r = 0; r < 2; r++) {
            LinearLayout rowLayout = new LinearLayout(this);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2; c++) {
                rowLayout.addView(buildSlot(panelStart[p] + r * 2 + c), tileParams());
            }
            grid.addView(rowLayout, new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        panelGrids[p] = grid;
        panel.addView(grid, new FrameLayout.LayoutParams(-1, -1));

        FrameLayout photoBox = new FrameLayout(this);
        photoBox.setClipToOutline(true);
        photoBox.setBackground(panelBackground());

        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photoBox.addView(iv, new FrameLayout.LayoutParams(-1, -1));

        TextView hint = makeText("", 13, 0xFFFFFFFF);
        photoBox.addView(hint, new FrameLayout.LayoutParams(-1, -1));

        photoBox.setOnClickListener(v -> onPhotoClick(p));
        panelPhotos[p] = iv;
        panelHints[p] = hint;
        photoBoxes[p] = photoBox;

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(-1, -1);
        plp.setMargins(dp(6), dp(6), dp(6), dp(6));
        panel.addView(photoBox, plp);

        TextView modeBtn = makeText("Kare ayarı", 12, 0xFFFFFFFF);
        modeBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        modeBtn.setBackground(roundBox(0xCC0B0B0B, 0xFFE53935, 12));
        modeBtn.setOnClickListener(v -> showModeDialog(p));
        modeBtn.setVisibility(View.GONE);
        panelModeButtons[p] = modeBtn;
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        mlp.setMargins(0, dp(2), dp(2), 0);
        panel.addView(modeBtn, mlp);

        return panel;
    }

    private LinearLayout buildBottomRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(20), dp(10), dp(20), dp(14));
        for (int i = 0; i < 5; i++) {
            row.addView(buildSlot(BOTTOM_START + i), tileParams());
        }
        return row;
    }

    private LinearLayout.LayoutParams tileParams() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
        lp.setMargins(dp(6), dp(6), dp(6), dp(6));
        return lp;
    }

    private View buildSlot(int idx) {
        FrameLayout box = new FrameLayout(this);
        box.setClipToOutline(true);

        ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setVisibility(View.GONE);
        box.addView(photo, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        content.addView(icon, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView label = makeText("", 14, 0xFFFFFFFF);
        content.addView(label);
        box.addView(content, new FrameLayout.LayoutParams(-1, -1));

        boxes[idx] = box;
        photos[idx] = photo;
        icons[idx] = icon;
        labels[idx] = label;

        box.setOnClickListener(v -> onSlotClick(idx));
        box.setOnLongClickListener(v -> {
            if (slots[idx] == null || slots[idx].isEmpty()) return false;
            ClipData clip = ClipData.newPlainText("slot", String.valueOf(idx));
            v.startDragAndDrop(clip, new View.DragShadowBuilder(v), null, 0);
            return true;
        });
        box.setOnDragListener((v, e) -> onSlotDrag(v, e, idx));

        bindSlot(idx);
        return box;
    }

    private void loadPanelModes() {
        panelModes[0] = prefs.getString("mode_sol", "apps");
        panelModes[1] = prefs.getString("mode_sag", "apps");
    }

    private void applyPanelModes() {
        for (int p = 0; p < 2; p++) {
            boolean photo = "photo".equals(panelModes[p]);
            panelGrids[p].setVisibility(photo ? View.GONE : View.VISIBLE);
            photoBoxes[p].setVisibility(photo ? View.VISIBLE : View.GONE);
            panelModeButtons[p].setVisibility(editMode ? View.VISIBLE : View.GONE);
            if (photo) bindPanelPhoto(p);
        }
    }

    private void bindPanelPhoto(int p) {
        File f = findPanelPhoto(p);
        if (f != null) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 2;
            panelPhotos[p].setImageBitmap(BitmapFactory.decodeFile(f.getAbsolutePath(), opts));
            panelHints[p].setText("");
        } else {
            panelPhotos[p].setImageDrawable(null);
            panelHints[p].setText("Resim için\n" + panelNames[p] + ".jpg\ndosyasını\nNavisun klasörüne koyun");
        }
    }

    private File findPanelPhoto(int p) {
        String[] exts = {"jpg", "jpeg", "png"};
        for (String ext : exts) {
            File f = new File(dir, panelNames[p] + "." + ext);
            if (f.exists()) return f;
        }
        return null;
    }

    private void showModeDialog(int p) {
        String[] items = {"Dört kısayol", "Tek resim", "Resme dokununca açılacak uygulama"};
        new AlertDialog.Builder(this)
                .setTitle(panelTitles[p])
                .setItems(items, (dialog, which) -> {
                    if (which == 2) {
                        showPicker(panelStart[p]);
                    } else {
                        panelModes[p] = (which == 0) ? "apps" : "photo";
                        prefs.edit().putString(p == 0 ? "mode_sol" : "mode_sag", panelModes[p]).apply();
                        applyPanelModes();
                    }
                })
                .show();
    }

    private void onPhotoClick(int p) {
        if (editMode) {
            showModeDialog(p);
            return;
        }
        String pkg = slots[panelStart[p]];
        if (pkg == null || pkg.isEmpty()) {
            Toast.makeText(this, "Düzenle'den bu resme bir uygulama seçin", Toast.LENGTH_SHORT).show();
        } else {
            openApp(pkg);
        }
    }

    private void bindSlot(int idx) {
        boxes[idx].setBackground(tileBackground(idx));
        labels[idx].setTextColor(themeColor("yazi", 0xFFFFFFFF));
        labels[idx].setShadowLayer(6f, 0f, 0f, 0xFF000000);

        File photoFile = findSlotPhoto(idx);
        if (photoFile != null) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 2;
            Bitmap bmp = BitmapFactory.decodeFile(photoFile.getAbsolutePath(), opts);
            photos[idx].setImageBitmap(bmp);
            photos[idx].setVisibility(View.VISIBLE);
        } else {
            photos[idx].setImageDrawable(null);
            photos[idx].setVisibility(View.GONE);
        }

        String pkg = slots[idx];
        if (pkg == null || pkg.isEmpty()) {
            icons[idx].setImageDrawable(null);
            icons[idx].setVisibility(View.GONE);
            labels[idx].setText("+ Ekle");
            return;
        }
        PackageManager pm = getPackageManager();
        try {
            icons[idx].setImageDrawable(pm.getApplicationIcon(pkg));
            icons[idx].setVisibility(View.VISIBLE);
            labels[idx].setText(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString());
        } catch (PackageManager.NameNotFoundException e) {
            icons[idx].setVisibility(View.GONE);
            labels[idx].setText("Yok");
        }
    }

    private GradientDrawable tileBackground(int idx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(themeColor("kutu" + (idx + 1), themeColor("kutu_dolgu", 0xFF141414)));
        g.setCornerRadius(dp(18));
        g.setStroke(dp(3), themeColor("kutu_kenar", 0xFFE53935));
        return g;
    }

    private GradientDrawable panelBackground() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(themeColor("kutu_dolgu", 0xFF141414));
        g.setCornerRadius(dp(18));
        g.setStroke(dp(3), themeColor("kutu_kenar", 0xFFE53935));
        return g;
    }

    private File findSlotPhoto(int idx) {
        String[] exts = {"jpg", "jpeg", "png"};
        for (String ext : exts) {
            File f = new File(dir, "kutu" + (idx + 1) + "." + ext);
            if (f.exists()) return f;
        }
        return null;
    }

    private void ensureThemeFile() {
        dir.mkdirs();
        File f = new File(dir, THEME_FILE);
        if (f.exists()) return;
        try (FileWriter w = new FileWriter(f)) {
            w.write(DEFAULT_THEME);
        } catch (IOException ignored) {
        }
    }

    private void loadTheme() {
        theme.clear();
        File f = new File(dir, THEME_FILE);
        if (!f.exists()) return;
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int eq = line.indexOf('=');
                if (eq > 0) {
                    theme.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
                }
            }
        } catch (IOException ignored) {
        }
    }

    private int themeColor(String key, int def) {
        String v = theme.get(key);
        if (v == null) return def;
        try {
            return Color.parseColor(v);
        } catch (IllegalArgumentException e) {
            return def;
        }
    }

    private void onSlotClick(int idx) {
        if (editMode || slots[idx] == null || slots[idx].isEmpty()) {
            showPicker(idx);
        } else {
            openApp(slots[idx]);
        }
    }

    private boolean onSlotDrag(View v, DragEvent e, int idx) {
        switch (e.getAction()) {
            case DragEvent.ACTION_DRAG_STARTED:
                return true;
            case DragEvent.ACTION_DRAG_ENTERED:
                v.setAlpha(0.6f);
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
            case DragEvent.ACTION_DRAG_ENDED:
                v.setAlpha(1f);
                return true;
            case DragEvent.ACTION_DROP:
                v.setAlpha(1f);
                if (e.getClipData() != null) {
                    int from = Integer.parseInt(e.getClipData().getItemAt(0).getText().toString());
                    swapSlots(from, idx);
                }
                return true;
        }
        return true;
    }

    private void swapSlots(int from, int to) {
        if (from == to) return;
        String tmp = slots[from];
        slots[from] = slots[to];
        slots[to] = tmp;
        saveSlots();
        for (int i = 0; i < SLOT_COUNT; i++) bindSlot(i);
    }

    private void toggleEdit() {
        editMode = !editMode;
        editButton.setText(editMode ? "Bitti" : "Düzenle");
        editButton.setTextColor(editMode ? 0xFFE53935 : 0xFFFFFFFF);
        applyPanelModes();
        Toast.makeText(this,
                editMode ? "Kutulara dokunup uygulama seçin" : "Düzenleme kapandı",
                Toast.LENGTH_SHORT).show();
    }

    private void showPicker(int idx) {
        List<String[]> apps = loadLaunchableApps();
        String[] names = new String[apps.size() + 1];
        names[0] = "Boşalt";
        for (int i = 0; i < apps.size(); i++) names[i + 1] = apps.get(i)[0];

        new AlertDialog.Builder(this)
                .setTitle("Uygulama seç")
                .setItems(names, (dialog, which) -> {
                    slots[idx] = (which == 0) ? "" : apps.get(which - 1)[1];
                    saveSlots();
                    bindSlot(idx);
                })
                .show();
    }

    private List<String[]> loadLaunchableApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> infos = pm.queryIntentActivities(main, 0);

        List<String[]> list = new ArrayList<>();
        for (ResolveInfo ri : infos) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            list.add(new String[]{ri.loadLabel(pm).toString(), pkg});
        }
        list.sort((a, b) -> a[0].compareToIgnoreCase(b[0]));
        return list;
    }

    private void openApp(String pkg) {
        Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
        if (intent != null) {
            startActivity(intent);
        } else {
            Toast.makeText(this, "Uygulama bulunamadı: " + pkg, Toast.LENGTH_SHORT).show();
        }
    }

    private void loadSlots() {
        String raw = prefs.getString("slots", null);
        String[] parts = (raw == null) ? DEFAULT_APPS : raw.split("\\|", -1);
        for (int i = 0; i < SLOT_COUNT; i++) {
            slots[i] = (i < parts.length) ? parts[i] : "";
        }
    }

    private void saveSlots() {
        prefs.edit().putString("slots", TextUtils.join("|", slots)).apply();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView makeText(String text, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private GradientDrawable roundBox(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(2), stroke);
        return g;
    }
}
