package br.com.maredevidro;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Random;

final class Art {
    static final int VOID = 0xFF071218, INK = 0xFF0A171F, PANEL = 0xFF10232C;
    static final int SURFACE = 0xFF15303A, BORDER = 0xFF31515A, TEXT = 0xFFE9F5F1;
    static final int SOFT = 0xFFA2B8BF, MUTED = 0xFF78959F, MINT = 0xFF74F0C4;
    static final int PEACH = 0xFFFFAE7E, ALERT = 0xFFFF837C, AMBER = 0xFFEED282;
    static final int WHITE = Color.WHITE;
    static final int W = 1280, H = 720;
    private static final int[] ROOM_COLORS = {0xFF173B37, 0xFF183440, 0xFF25344A,
        0xFF39362D, 0xFF173943, 0xFF3C302E};

    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final RectF box = new RectF();
    final Path path = new Path();
    final Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL);
    final Typeface bold = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    final Typeface heavy = Typeface.create("sans-serif-condensed", Typeface.BOLD);
    final Typeface mono = Typeface.create("monospace", Typeface.NORMAL);
    Canvas c;
    private final Bitmap ocean;
    private final Bitmap station;

    Art() {
        ocean = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        station = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        c = new Canvas(ocean);
        paintOcean();
        c = new Canvas(station);
        paintStation();
    }

    static int alpha(int color, int a) {
        return (color & 0xFFFFFF) | (a << 24);
    }

    private void fill(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    private void stroke(int color, float width) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(color);
    }

    void rect(float l, float t, float r, float b, int color) {
        fill(color);
        c.drawRect(l, t, r, b, p);
    }

    void round(float l, float t, float r, float b, float radius, int color) {
        fill(color);
        box.set(l, t, r, b);
        c.drawRoundRect(box, radius, radius, p);
    }

    void frame(float l, float t, float r, float b, float radius, int color, float width) {
        stroke(color, width);
        box.set(l, t, r, b);
        c.drawRoundRect(box, radius, radius, p);
    }

    void line(float x, float y, float xx, float yy, int color, float width) {
        stroke(color, width);
        c.drawLine(x, y, xx, yy, p);
    }

    void disc(float x, float y, float radius, int color) {
        fill(color);
        c.drawCircle(x, y, radius, p);
    }

    void ring(float x, float y, float radius, int color, float width) {
        stroke(color, width);
        c.drawCircle(x, y, radius, p);
    }

    void oval(float l, float t, float r, float b, int color) {
        fill(color);
        box.set(l, t, r, b);
        c.drawOval(box, p);
    }

    void arc(float x, float y, float radius, float start, float sweep, int color, float width) {
        stroke(color, width);
        box.set(x - radius, y - radius, x + radius, y + radius);
        c.drawArc(box, start, sweep, false, p);
    }

    void poly(int color, float... xy) {
        path.rewind();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) path.lineTo(xy[i], xy[i + 1]);
        path.close();
        fill(color);
        c.drawPath(path, p);
    }

    void text(String value, float x, float y, float size, int color, Typeface face) {
        fill(color);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(face);
        p.setTextSize(size);
        c.drawText(value, x, y, p);
    }

    void center(String value, float x, float y, float size, int color, Typeface face) {
        fill(color);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(face);
        p.setTextSize(size);
        c.drawText(value, x, y, p);
    }

    void right(String value, float x, float y, float size, int color, Typeface face) {
        fill(color);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setTypeface(face);
        p.setTextSize(size);
        c.drawText(value, x, y, p);
    }

    void card(float l, float t, float r, float b, int accent) {
        round(l, t, r, b, 14, PANEL);
        frame(l, t, r, b, 14, accent, 1);
    }

    void badge(String value, float x, float y, int color) {
        p.setTypeface(mono);
        p.setTextSize(15);
        float width = p.measureText(value) + 39;
        round(x, y, x + width, y + 29, 14, alpha(color, 27));
        disc(x + 15, y + 14.5f, 3.2f, color);
        text(value, x + 25, y + 20, 15, color, mono);
    }

    void button(String value, float l, float t, float r, float b, int accent, boolean solid, boolean enabled) {
        int background = !enabled ? INK : solid ? accent : alpha(accent, 20);
        int border = enabled ? alpha(accent, solid ? 230 : 123) : alpha(BORDER, 112);
        int foreground = !enabled ? MUTED : solid ? VOID : accent;
        round(l, t, r, b, 9, background);
        frame(l, t, r, b, 9, border, 1);
        center(value, (l + r) / 2, (t + b) / 2 + 7, 21, foreground, bold);
    }

    void ocean() {
        fill(WHITE);
        c.drawBitmap(ocean, 0, 0, p);
    }

    private void paintOcean() {
        fill(WHITE);
        p.setShader(new LinearGradient(0, 0, W * .7f, H, 0xFF0B232D, VOID, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(new RadialGradient(960, 345, 590, 0x80315860, 0x00315860, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
        for (int x = 0; x < W; x += 48) line(x, 0, x, H, 0x112F6976, 1);
        for (int y = 0; y < H; y += 48) line(0, y, W, y, 0x112F6976, 1);
        Random random = new Random(490);
        for (int i = 0; i < 210; i++) {
            float x = random.nextFloat() * W;
            float y = random.nextFloat() * H;
            disc(x, y, .5f + random.nextFloat() * 2, alpha(MINT, 14 + random.nextInt(49)));
        }
        for (int j = 0; j < 7; j++) {
            path.rewind();
            path.moveTo(0, 607 + j * 18);
            path.cubicTo(290, 580 + j * 23, 451, 736 + j * 8, 735, 642 + j * 12);
            path.cubicTo(940, 542 + j * 22, 1070, 568 + j * 17, W, 639 + j * 11);
            stroke(0x292F6368, 1);
            c.drawPath(path, p);
        }
    }

    void sonar(float x, float y, float age) {
        final float radius = 223;
        c.save();
        c.translate(x, y);
        disc(0, 0, radius + 19, 0x8D06161F);
        ring(0, 0, radius + 18, 0xFF264956, 2);
        ring(0, 0, radius, 0xFF39636D, 1);
        for (int i = 1; i < 5; i++) ring(0, 0, i * radius / 5, 0xFF21434D, 1);
        line(-radius, 0, radius, 0, 0xFF254955, 1);
        line(0, -radius, 0, radius, 0xFF254955, 1);
        for (int i = 0; i < 80; i++) {
            c.save();
            c.rotate(i * 4.5f);
            line(0, -radius - 8, 0, -radius + (i % 5 == 0 ? 8 : -2), i % 5 == 0 ? MUTED : BORDER, 1);
            c.restore();
        }
        arc(0, 0, radius + 18, -118, 55, MINT, 3);
        arc(0, 0, radius + 18, 73, 53, PEACH, 3);
        float angle = (age * 26) % 360;
        for (int i = 0; i < 28; i++) {
            c.save();
            c.rotate(angle - i * 2);
            line(0, 0, radius, 0, alpha(MINT, 84 - i * 3), i == 0 ? 2 : 5);
            c.restore();
        }
        float[][] samples = {{-136, 66}, {101, -128}, {131, 112}, {-87, -154}, {178, -34}, {-145, -14}};
        for (int i = 0; i < samples.length; i++) {
            float sx = samples[i][0], sy = samples[i][1];
            int opacity = (int) (100 + 65 * Math.sin(age * 1.6 + i * 2));
            ring(sx, sy, 9, alpha(MINT, opacity), 1);
            disc(sx, sy, 3, alpha(MINT, 220));
        }
        c.save();
        c.rotate(-16);
        poly(0xFF102C36, -108, -38, -68, -76, 62, -76, 110, -43, 126, 0, 110, 43, 62, 76,
            -68, 76, -108, 38, -129, 0);
        oval(-107, -54, 104, 54, 0xFF346573);
        oval(-91, -44, 94, 44, 0xFF123947);
        oval(-61, -33, 87, 33, 0xFF1C5260);
        for (int i = 0; i < 3; i++) {
            float dx = -31 + i * 30;
            ring(dx, 0, 11, 0xFF76929C, 2);
            disc(dx, 0, 8, i == 2 ? MINT : 0xFF4A96A1);
        }
        poly(0xFF26535D, -74, -23, -138, -37, -115, 0, -138, 37, -74, 23);
        poly(0xFF448188, -30, -36, -13, -65, 40, -56, 66, -35);
        poly(0xFF245460, -32, 38, -5, 68, 54, 60, 69, 36);
        line(-67, -43, 54, -43, MINT, 2);
        line(-62, 44, 55, 44, PEACH, 2);
        disc(95, -13, 5, PEACH);
        disc(95, 13, 5, MINT);
        c.restore();
        c.restore();
    }

    void station() {
        fill(WHITE);
        c.drawBitmap(station, 0, 0, p);
    }

    private void paintStation() {
        for (Station.Zone link : Station.LINKS) {
            round(link.left - 6, link.top - 6, link.right + 6, link.bottom + 6, 7, 0xFF294853);
            rect(link.left, link.top, link.right, link.bottom, 0xFF20363F);
            boolean horizontal = link.right - link.left > link.bottom - link.top;
            float midX = (link.left + link.right) / 2, midY = (link.top + link.bottom) / 2;
            if (horizontal) {
                line(link.left, midY, link.right, midY, 0xFF3E5D67, 2);
                for (int d = -25; d <= 25; d += 13) line(midX + d, link.top + 5, midX + d, link.bottom - 5, 0xFF314D58, 1);
            } else {
                line(midX, link.top, midX, link.bottom, 0xFF3E5D67, 2);
                for (int d = -25; d <= 25; d += 13) line(link.left + 5, midY + d, link.right - 5, midY + d, 0xFF314D58, 1);
            }
        }
        for (int i = 0; i < Station.ROOMS.length; i++) {
            Station.Zone z = Station.ROOMS[i];
            round(z.left - 8, z.top - 9, z.right + 8, z.bottom + 9, 20, 0xAF061117);
            round(z.left - 5, z.top - 5, z.right + 5, z.bottom + 5, 17, 0xFF385562);
            round(z.left, z.top, z.right, z.bottom, 12, ROOM_COLORS[i]);
            frame(z.left + 6, z.top + 6, z.right - 6, z.bottom - 6, 10, 0x445B8390, 1);
            for (float y = z.top + 38; y < z.bottom - 13; y += 27) {
                line(z.left + 10, y, z.right - 10, y, 0x275F8891, 1);
            }
            for (float x = z.left + 35; x < z.right - 12; x += 28) {
                line(x, z.top + 24, x, z.bottom - 10, 0x225F8891, 1);
            }
            line(z.left + 15, z.top + 31, z.right - 15, z.top + 31, 0x666A9292, 1);
            disc(z.left + 18, z.top + 18, 3, i == 3 || i == 5 ? PEACH : MINT);
            text(z.name.toUpperCase(java.util.Locale.ROOT), z.left + 30, z.top + 24, 15, TEXT, mono);
            for (int bolt = 0; bolt < 4; bolt++) {
                float bx = bolt % 2 == 0 ? z.left + 12 : z.right - 12;
                float by = bolt < 2 ? z.top + 10 : z.bottom - 10;
                disc(bx, by, 2, 0x807A9BA6);
            }
            furnishing(i, z);
        }
        door(472, 262, true); door(530, 262, true); door(750, 262, true); door(808, 262, true);
        door(472, 503, true); door(530, 503, true); door(750, 503, true); door(808, 503, true);
        door(350, 350, false); door(350, 408, false); door(640, 350, false); door(640, 408, false);
        door(930, 350, false); door(930, 408, false);
    }

    private void door(float x, float y, boolean vertical) {
        c.save();
        c.translate(x, y);
        if (!vertical) c.rotate(90);
        rect(-8, -28, 8, 28, 0xFF223B46);
        line(0, -19, 0, 19, 0xFF56737E, 1);
        round(-7, -29, 7, -22, 3, 0xFF659391);
        round(-7, 22, 7, 29, 3, 0xFF659391);
        c.restore();
    }

    private void furnishing(int i, Station.Zone zone) {
        float x = (zone.left + zone.right) / 2, y = zone.top + 60;
        switch (i) {
            case 0:
                for (int k = -1; k <= 1; k++) {
                    float a = x + k * 48;
                    round(a - 18, y - 15, a + 18, y + 15, 5, 0xFF214952);
                    frame(a - 18, y - 15, a + 18, y + 15, 5, 0xFF4C8583, 2);
                    for (int p = -1; p < 2; p++) {
                        oval(a + p * 8 - 5, y - 7, a + p * 8 + 5, y + 7, p == 0 ? 0xFF75B38C : 0xFF3E8C70);
                    }
                }
                break;
            case 1:
                line(x - 55, y + 4, x + 55, y + 4, 0xFF4C6B78, 8);
                for (int k = -3; k <= 3; k++) {
                    line(x + k * 15, y - 7, x + k * 15, y + 1, k % 2 == 0 ? MINT : MUTED, 2);
                }
                break;
            case 2:
                oval(x - 61, y - 17, x + 61, y + 20, 0xFF0F283A);
                for (int k = 1; k < 4; k++) oval(x - 53, y + k * 4 - 9, x + 53, y + k * 4 - 7, 0xFF406A82);
                disc(x + 28, y - 4, 3, PEACH);
                break;
            case 3:
                round(x - 61, y - 14, x + 61, y + 17, 5, 0xFF584A39);
                for (int k = -2; k <= 2; k++) {
                    round(x + k * 22 - 7, y - 8, x + k * 22 + 7, y + 9, 2, 0xFF97785A);
                }
                break;
            case 4:
                line(x - 63, y, x + 63, y, 0xFF527681, 9);
                for (int k = -1; k <= 1; k++) {
                    disc(x + k * 48, y, 14, 0xFF21414C);
                    ring(x + k * 48, y, 11, 0xFF69A0AD, 2);
                    line(x + k * 48, y, x + k * 48 + 5, y - 5, MINT, 2);
                }
                break;
            default:
                round(x - 58, y - 15, x + 58, y + 15, 6, 0xFF694D40);
                for (int k = -4; k <= 4; k++) line(x + k * 11, y - 8, x + k * 11 - 4, y + 8, 0xFFB68561, 2);
                break;
        }
    }

    void suit(float x, float y, int color, float size, float gait, int id, boolean ghost) {
        c.save();
        c.translate(x, y);
        c.scale(size, size);
        int a = ghost ? 110 : 255;
        float stride = (float) Math.sin(gait) * 2;
        oval(-14, 4, 14, 14, 0x75030D13);
        round(-9, 1 + stride, -2, 12 + stride, 2, alpha(0xFF0B1C24, a));
        round(2, 1 - stride, 9, 12 - stride, 2, alpha(0xFF0B1C24, a));
        round(-15, -9, -7, 7, 3, alpha(0xFF385665, a));
        round(7, -9, 15, 7, 3, alpha(0xFF385665, a));
        poly(alpha(color, a), -15, -9, -8, -14, 8, -14, 15, -9, 11, 3, 0, 8, -11, 3);
        poly(alpha(0xFF18323D, a), -9, -15, -4, -21, 7, -21, 12, -14, 8, -5, -6, -5);
        round(-5, -15, 9, -8, 3, alpha(0xFFD5F3F2, a));
        line(-2, -12, 6, -12, alpha(0xFF498391, a), 1);
        rect(-6, -4, 7, 1, alpha(0xFF27404A, a));
        for (int k = 0; k < 3; k++) {
            if (((id + 1) & (1 << k)) != 0) disc(-4 + k * 4, -1.5f, 1, alpha(WHITE, a));
        }
        c.restore();
    }

    void console(float x, float y, int color, boolean focused, boolean checked) {
        if (focused) ring(x, y, 20, alpha(color, 190), 2);
        round(x - 15, y - 13, x + 15, y + 13, 5, 0xFF091C25);
        frame(x - 15, y - 13, x + 15, y + 13, 5, alpha(color, 200), 1.5f);
        round(x - 9, y - 7, x + 9, y + 4, 2, alpha(color, 55));
        if (checked) {
            line(x - 5, y - 2, x - 1, y + 2, color, 2);
            line(x - 1, y + 2, x + 6, y - 5, color, 2);
        } else {
            line(x - 5, y - 3, x + 5, y - 3, color, 1);
            line(x - 5, y + 1, x + 1, y + 1, color, 1);
        }
        for (int k = -1; k < 2; k++) disc(x + k * 5, y + 8, 1.5f, color);
    }
}
