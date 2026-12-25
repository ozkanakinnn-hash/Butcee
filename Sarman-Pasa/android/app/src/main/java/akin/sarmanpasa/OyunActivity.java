package akin.sarmanpasa;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;

/** Oyunu tam ekran gösteren kabuk. Oyun tamamen cihazdaki dosyalardan çalışır, internet izni yoktur. */
public class OyunActivity extends Activity {
    private WebView oyun;

    @Override
    protected void onCreate(Bundle durum) {
        super.onCreate(durum);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        FrameLayout kok = new FrameLayout(this);
        kok.setBackgroundColor(Color.rgb(42, 28, 44));
        oyun = new WebView(this);
        oyun.setBackgroundColor(Color.rgb(42, 28, 44));
        oyun.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings ayar = oyun.getSettings();
        ayar.setJavaScriptEnabled(true);
        ayar.setDomStorageEnabled(true);
        ayar.setMediaPlaybackRequiresUserGesture(false);
        ayar.setTextZoom(100);
        kok.addView(oyun, new FrameLayout.LayoutParams(-1, -1));
        setContentView(kok);
        // Çentik (kamera deliği) oyunun üstüne binmesin
        if (Build.VERSION.SDK_INT >= 28) {
            kok.setOnApplyWindowInsetsListener((v, i) -> {
                if (i.getDisplayCutout() != null) {
                    v.setPadding(i.getDisplayCutout().getSafeInsetLeft(), i.getDisplayCutout().getSafeInsetTop(),
                            i.getDisplayCutout().getSafeInsetRight(), i.getDisplayCutout().getSafeInsetBottom());
                } else {
                    v.setPadding(0, 0, 0, 0);
                }
                return i;
            });
        }
        oyun.loadUrl("file:///android_asset/index.html");
    }

    @SuppressWarnings("deprecation")
    private void tamEkran() {
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    @Override public void onWindowFocusChanged(boolean odak) { super.onWindowFocusChanged(odak); if (odak) tamEkran(); }
    @Override protected void onPause() { super.onPause(); oyun.onPause(); }
    @Override protected void onResume() { super.onResume(); oyun.onResume(); }
    @Override protected void onDestroy() { oyun.destroy(); super.onDestroy(); }
}
