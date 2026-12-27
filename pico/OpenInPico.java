package org.ungoogled.chromium.picoxr;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** Explicit handoff for pages that need PICO's native immersive player. */
public final class OpenInPico extends Activity {
    private final boolean zh = Locale.getDefault().getLanguage().equals("zh");

    static URI webUrl(String text) {
        if (text == null) return null;
        try {
            URI url = new URI(text.trim());
            if (!"https".equalsIgnoreCase(url.getScheme())
                    && !"http".equalsIgnoreCase(url.getScheme())) return null;
            if (url.getHost() == null || url.getRawUserInfo() != null) return null;
            return url;
        } catch (URISyntaxException ignored) {
            return null;
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Intent input = getIntent();
        URI url = Intent.ACTION_SEND.equals(input.getAction())
                ? webUrl(input.getStringExtra(Intent.EXTRA_TEXT)) : null;
        if (url == null) {
            Toast.makeText(this, zh ? "请选择单个网页链接" : "Share a single web link",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(zh ? "在 PICO 浏览器中打开？" : "Open in PICO Browser?")
                .setMessage(url.getHost() + "\n\n" + (zh
                        ? "原装浏览器将收到完整网址。当前标签页会保留在 Chromium 中。"
                        : "PICO Browser will receive the full URL. Your tab stays in Chromium."))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(zh ? "打开" : "Open", (dialog, which) -> open(url))
                .setOnDismissListener(dialog -> finish())
                .show();
    }

    private void open(URI url) {
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url.toASCIIString()).normalizeScheme())
                .setPackage("com.picoxr.browser")
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(view);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, zh ? "没有可用的 PICO 浏览器" : "PICO Browser unavailable",
                    Toast.LENGTH_LONG).show();
        }
    }
}
