package com.clean.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Cat ears, paw prints and hearts drawn over the wallpaper. */
class Kitty extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent;

    Kitty(Context c, int accent) {
        super(c);
        this.accent = accent;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float u = getResources().getDisplayMetrics().density;
        p.setColor((accent & 0x00FFFFFF) | 0x55000000);
        ear(c, w - 190 * u, 34 * u, u);
        ear(c, w - 100 * u, 34 * u, u);
        paw(c, 22 * u, h * 0.35f, u);
        paw(c, w - 24 * u, h * 0.7f, u);
        paw(c, w - 48 * u, h * 0.6f, u * 0.7f);
        p.setColor(0x66FF9FCF);
        heart(c, 30 * u, h - 34 * u, u);
        heart(c, w * 0.62f, 16 * u, u * 0.7f);
        p.setColor(0x6689CFF0);
        heart(c, w - 34 * u, h - 60 * u, u * 0.8f);
    }

    private void ear(Canvas c, float x, float y, float u) {
        Path path = new Path();
        path.moveTo(x, y);
        path.lineTo(x + 18 * u, y - 30 * u);
        path.lineTo(x + 50 * u, y);
        path.close();
        c.drawPath(path, p);
    }

    private void paw(Canvas c, float x, float y, float u) {
        c.drawCircle(x, y, 11 * u, p);
        c.drawCircle(x - 14 * u, y - 12 * u, 5 * u, p);
        c.drawCircle(x - 5 * u, y - 19 * u, 5 * u, p);
        c.drawCircle(x + 6 * u, y - 19 * u, 5 * u, p);
        c.drawCircle(x + 15 * u, y - 12 * u, 5 * u, p);
    }

    private void heart(Canvas c, float x, float y, float u) {
        Path path = new Path();
        path.moveTo(x, y + 12 * u);
        path.cubicTo(x - 22 * u, y - 4 * u, x - 8 * u, y - 18 * u, x, y - 6 * u);
        path.cubicTo(x + 8 * u, y - 18 * u, x + 22 * u, y - 4 * u, x, y + 12 * u);
        c.drawPath(path, p);
    }
}
