package org.pockettank.sim;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.nio.ByteBuffer;

import org.libsdl.app.SDLActivity;

/* The pocket-tank simulator (sim/) in SDL3's activity: libSDL3.so, then
 * libmain.so (apktank/platform/android_main.c + the sim). */
public class PocketTankActivity extends SDLActivity {
    @Override
    protected String[] getLibraries() {
        return new String[] { "SDL3", "main" };
    }

    /* Edge to edge: draw behind the bars and the cutout, bars hidden
     * (swipe to show them for a moment). */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= 30
                ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController ic = getWindow().getInsetsController();
            if (ic != null) {
                ic.hide(WindowInsets.Type.systemBars());
                ic.setSystemBarsBehavior(
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        }
    }

    /* -PptJavaPresent=ON (android_ui.inc's android_java_present): the frame through this view in the
     * activity's own window, above SDL's surface, for a ROM whose SurfaceView layers never reach the screen
     * (LineageOS 14.1 on a Fire HD 6). Called on SDL's thread each frame with the sim's RGB565 canvas, where
     * the glass sits and the MENU button; drawn on the UI thread. The view takes no touches: they fall
     * through to SDL's surface beneath, as before. */
    private final Object frameLock = new Object();
    private Bitmap frame;
    private final RectF frameDst = new RectF(), frameBtn = new RectF();
    private boolean frameBtnOn, frameBtnHeld, frameNight;
    private FrameView frameView;
    private boolean frameViewAsked;

    public void presentFrame(ByteBuffer buf, int w, int h, float dx, float dy, float dw, float dh,
                             float bx, float by, float bw, float bh, boolean btnOn, boolean btnHeld, boolean night) {
        synchronized (frameLock) {
            if (frame == null || frame.getWidth() != w || frame.getHeight() != h)
                frame = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            buf.rewind();
            frame.copyPixelsFromBuffer(buf);
            frameDst.set(dx, dy, dx + dw, dy + dh);
            frameBtn.set(bx, by, bx + bw, by + bh);
            frameBtnOn = btnOn; frameBtnHeld = btnHeld; frameNight = night;
        }
        if (frameView != null) { frameView.postInvalidate(); return; }
        if (frameViewAsked) return;
        frameViewAsked = true;
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (mLayout == null) { frameViewAsked = false; return; }
                FrameView v = new FrameView(PocketTankActivity.this);
                mLayout.addView(v, new RelativeLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                frameView = v;
            }
        });
    }

    private class FrameView extends View {
        private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG), ink = new Paint();

        FrameView(Context c) {
            super(c);
            setClickable(false);
            setFocusable(false);
        }

        @Override
        protected void onDraw(Canvas c) {
            c.drawColor(Color.BLACK);                    /* the bars, as sim_present clears */
            synchronized (frameLock) {
                if (frame == null) return;
                c.drawBitmap(frame, null, frameDst, pic);
                if (!frameBtnOn) return;                 /* android_draw_menu_button's MENU button */
                RectF r = frameBtn;
                ink.setStyle(Paint.Style.FILL);
                ink.setColor(Color.argb(frameBtnHeld ? 220 : 150, 4, 18, 24));
                c.drawRect(r, ink);
                int a = frameNight ? 90 : (frameBtnHeld ? 255 : 190);
                ink.setColor(Color.argb(a, 150, 215, 225));
                float t = (float) Math.ceil(r.height() * 0.035f);
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeWidth(t);
                c.drawRect(r.left + t / 2, r.top + t / 2, r.right - t / 2, r.bottom - t / 2, ink);
                ink.setStyle(Paint.Style.FILL);
                float bw = r.width() * 0.52f, bh = (float) Math.ceil(r.height() * 0.085f), bx = r.left + (r.width() - bw) / 2;
                for (int k = 0; k < 3; k++) {
                    float cy = r.top + r.height() * (0.30f + 0.20f * k);
                    c.drawRect(bx, cy - bh / 2, bx + bw, cy + bh / 2, ink);
                }
            }
        }
    }

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    /* SDL_ShowMessageBox's dialog (the sim's menu and HOW TO PLAY, android_ui.inc), in place
     * of SDL's own: the buttons three to a row (SDL's one row cut the sixth off a landscape
     * phone's dialog), Back or a tap outside answers with the ESCAPE button (SDL's dialog
     * cannot be cancelled), and a long message reads from the left and scrolls. The answer
     * goes back the way SDL's does: messageboxSelection, then a notify on dismiss. */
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

        final AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).create();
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
        if (msg != null && !msg.isEmpty()) {
            TextView message = new TextView(this);
            message.setText(msg);
            message.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            message.setLineSpacing(0, 1.15f);
            int lines = msg.split("\n").length;
            message.setGravity(lines > 2 ? Gravity.START : Gravity.CENTER_HORIZONTAL);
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
