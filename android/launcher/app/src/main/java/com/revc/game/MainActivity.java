package com.revc.game;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Launcher screen: PLAY, game data status, and the player's own loading screens as background. */
public class MainActivity extends Activity {
    private static final int AMBER = 0xFFFFB021;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Bitmap> art = new ArrayList<>();
    private ImageView background;
    private TextView status, data;
    private View games, dataPage;
    private TextView gamesTab, dataTab;
    private int artIndex;
    private boolean loadingArt;

    private final Runnable slideshow = new Runnable() {
        @Override
        public void run() {
            if (!art.isEmpty()) background.setImageBitmap(art.get(artIndex++ % art.size()));
            handler.postDelayed(this, 6000);
        }
    };

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView button(String label, int fill, int textColor, Runnable action) {
        TextView b = text(label, 15, textColor, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(22), dp(11), dp(22), dp(11));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(5));
        b.setBackground(bg);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private LinearLayout column(View... views) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        for (View v : views) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            l.addView(v, lp);
        }
        return l;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        FrameLayout root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF150830, 0xFF8C1E6B, 0xFFFA8C4D}));
        background = new ImageView(this);
        background.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(background);
        View shade = new View(this);
        shade.setBackgroundColor(0x66000000);
        root.addView(shade);

        status = text("", 13, Color.WHITE, true);
        games = column(text("VICE\nCITY", 52, Color.WHITE, true),
                button("\u25B6  PLAY", Color.WHITE, Color.BLACK, this::play), status);
        data = text("", 16, Color.WHITE, false);
        dataPage = column(text("Game data", 26, Color.WHITE, true), data,
                button("ALLOW FILE ACCESS", AMBER, Color.BLACK, this::requestAccess));

        gamesTab = text("GAMES", 14, Color.WHITE, true);
        dataTab = text("DATA", 14, Color.WHITE, true);
        LinearLayout tabs = new LinearLayout(this);
        for (TextView tab : new TextView[]{gamesTab, dataTab}) {
            tab.setPadding(dp(14), dp(10), dp(14), dp(10));
            tab.setOnClickListener(v -> showPage(v == dataTab));
            tabs.addView(tab);
        }
        FrameLayout.LayoutParams top = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        top.setMargins(0, dp(8), dp(32), 0);
        root.addView(tabs, top);
        for (View page : new View[]{games, dataPage}) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.START | Gravity.CENTER_VERTICAL);
            lp.leftMargin = dp(48);
            root.addView(page, lp);
        }
        setContentView(root);
        showPage(false);
    }

    private void showPage(boolean showData) {
        games.setVisibility(showData ? View.GONE : View.VISIBLE);
        dataPage.setVisibility(showData ? View.VISIBLE : View.GONE);
        gamesTab.setTextColor(showData ? 0x80FFFFFF : AMBER);
        dataTab.setTextColor(showData ? AMBER : 0x80FFFFFF);
    }

    private boolean hasAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return Environment.isExternalStorageManager();
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                || checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == 0;
    }

    private void requestAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        }
    }

    /** Finds a file or folder whatever its capital letters are. */
    private static File child(File dir, String name) {
        File[] list = dir == null ? null : dir.listFiles();
        if (list != null) for (File f : list) if (f.getName().equalsIgnoreCase(name)) return f;
        return null;
    }

    private void play() {
        startActivity(new Intent(this, GameActivity.class));
    }

    @Override
    protected void onResume() {
        super.onResume();
        File dir = GameActivity.getGameDir();
        if (!dir.exists()) dir.mkdirs();
        boolean ready = hasAccess() && child(dir, "data") != null && child(dir, "models") != null;
        status.setText(ready ? "\u25CF  Ready to play" : "\u25CB  Game files needed (see DATA)");
        File saves = child(dir, "userfiles");
        File[] list = saves == null ? null : saves.listFiles((d, n) -> n.toLowerCase().endsWith(".b"));
        data.setText("Copy your GTA Vice City PC files into:\n" + dir.getAbsolutePath()
                + "\n\nFile access: " + (hasAccess() ? "allowed" : "not allowed yet")
                + "\nSaves: " + (list == null ? 0 : list.length) + " of 8"
                + "\nFree space: " + String.format("%.1f GB", dir.getUsableSpace() / 1e9));
        if (art.isEmpty() && !loadingArt && ready) loadArt(dir);
        handler.removeCallbacks(slideshow);
        handler.post(slideshow);
    }

    private void loadArt(File dir) {
        loadingArt = true;
        new Thread(() -> {
            List<Bitmap> found = new ArrayList<>();
            File txd = child(dir, "txd");
            File[] files = txd == null ? null : txd.listFiles((d, n) -> n.toLowerCase().startsWith("loadsc"));
            if (files != null) {
                Arrays.sort(files);
                for (File f : files) {
                    Bitmap b = TxdArt.load(f);
                    if (b != null) found.add(b);
                    if (found.size() == 8) break;
                }
            }
            handler.post(() -> {
                loadingArt = false;
                art.addAll(found);
                handler.removeCallbacks(slideshow);
                handler.post(slideshow);
            });
        }).start();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(slideshow);
        super.onPause();
    }
}
