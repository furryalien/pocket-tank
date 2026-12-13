package org.pockettank.sim;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.libsdl.app.SDLActivity;

/* apktank/legacy: the pocket-tank simulator (sim/) in SDL2 2.26's activity, for Android 4.1+:
 * libSDL2.so, then libmain.so (apktank/platform/android_main.c + the sim, through
 * legacy/compat's SDL3-on-SDL2 header). apktank/android's activity, less what API 16 lacks
 * (the display cutout, the insets controller: SDL2 hides the bars itself). */
public class PocketTankActivity extends SDLActivity {
    @Override
    protected String[] getLibraries() {
        return new String[] { "SDL2", "main" };
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    /* SDL_ShowMessageBox's dialog (the sim's menu and HOW TO PLAY, android_ui.inc), as in
     * apktank/android: the buttons three to a row, Back or a tap outside answers with the
     * ESCAPE button, a long message reads from the left and scrolls. The answer goes back
     * the way SDL's does: messageboxSelection, then a notify on dismiss. */
    @Override
    protected void messageboxCreateAndShow(Bundle args) {
        final String[] texts = args.getStringArray("buttonTexts");
        final int[] ids = args.getIntArray("buttonIds");
        final int[] flags = args.getIntArray("buttonFlags");
        int esc = -1;
        for (int i = 0; i < ids.length; i++) {
            if ((flags[i] & 0x00000002) != 0) esc = ids[i];   /* SDL_MESSAGEBOX_BUTTON_ESCAPEKEY_DEFAULT */
        }
        final int cancelId = esc;

        final AlertDialog dialog = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK).create();
        dialog.setTitle(args.getString("title"));
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface d) {
                messageboxSelection[0] = cancelId;
            }
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                synchronized (messageboxSelection) {
                    messageboxSelection.notify();
                }
            }
        });

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(8), dp(20), dp(12));

        String msg = args.getString("message");
        if (msg != null && msg.length() > 0) {
            TextView message = new TextView(this);
            message.setText(msg);
            message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            message.setLineSpacing(0, 1.15f);
            int lines = msg.split("\n").length;
            message.setGravity(lines > 2 ? Gravity.LEFT : Gravity.CENTER_HORIZONTAL);
            message.setPadding(0, 0, 0, dp(12));
            content.addView(message);
        }

        final int perRow = 3;
        LinearLayout row = null;
        for (int i = 0; i < texts.length; i++) {
            if (i % perRow == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER);
                content.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            Button b = new Button(this);
            b.setText(texts[i]);
            b.setAllCaps(false);
            final int id = ids[i];
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    messageboxSelection[0] = id;
                    dialog.dismiss();
                }
            });
            LinearLayout.LayoutParams lp = texts.length == 1
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(b, lp);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        dialog.setView(scroll);
        dialog.show();
    }
}
