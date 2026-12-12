package tv.grafit.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Monochrome tile marks, drawn once per state change with no bitmap decoding. */
final class Symbol extends View {
    private final int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int ink, surface;

    Symbol(Context context, int kind, int ink) {
        super(context);
        this.kind = kind;
        this.ink = ink;
        if (kind == 0) {
            path.moveTo(2, 9); path.lineTo(9, 9); path.cubicTo(10, 16, 13, 21, 17, 23);
            path.lineTo(17, 9); path.lineTo(24, 9); path.lineTo(24, 17);
            path.cubicTo(29, 16, 33, 12, 34, 9); path.lineTo(42, 9);
            path.cubicTo(40, 15, 36, 20, 32, 22); path.cubicTo(37, 24, 41, 28, 44, 34);
            path.lineTo(36, 34); path.cubicTo(32, 28, 28, 25, 24, 24); path.lineTo(24, 34);
            path.cubicTo(12, 34, 4, 25, 2, 9); path.close();
        } else if (kind == 1) {
            path.moveTo(4, 6); path.lineTo(37, 6); path.lineTo(37, 12);
            path.lineTo(16, 29); path.lineTo(37, 29); path.lineTo(37, 35);
            path.lineTo(3, 35); path.lineTo(3, 29); path.lineTo(24, 12); path.lineTo(4, 12); path.close();
        } else if (kind == 2) {
            path.moveTo(18, 12); path.lineTo(32, 20); path.lineTo(18, 28); path.close();
        } else if (kind == 3) {
            path.moveTo(18, 2); path.lineTo(35, 8); path.lineTo(35, 20);
            path.quadTo(34, 30, 18, 38); path.quadTo(2, 30, 1, 20);
            path.lineTo(1, 8); path.close();
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setInk(int ink, int surface) {
        this.ink = ink;
        this.surface = surface;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth() / (kind == 4 ? 40f : 52f), getHeight() / 40f);
        c.save();
        c.scale(s, s);
        p.setColor(ink);
        if (kind == 4) {
            for (int x = 0; x < 2; x++) for (int y = 0; y < 2; y++)
                c.drawRoundRect(x*23, y*23, x*23+17, y*23+17, 3, 3, p);
        } else {
            if (kind == 2) {
                c.drawRoundRect(0, 4, 49, 36, 9, 9, p);
                p.setColor(surface);
            }
            c.drawPath(path, p);
            if (kind == 3) {
                p.setColor(surface);
                c.drawRect(11, 12, 15, 26, p); c.drawRect(21, 12, 25, 26, p);
                c.drawRect(14, 17, 22, 21, p);
            }
        }
        c.restore();
    }
}
