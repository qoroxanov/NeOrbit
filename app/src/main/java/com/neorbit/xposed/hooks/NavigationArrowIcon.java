package com.neorbit.xposed.hooks;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;

import java.util.Locale;

/** A maneuver arrow with a small Yandex badge, chosen from the real Yandex Maps instruction text. */
public final class NavigationArrowIcon {
    static final int STRAIGHT = 0;
    static final int LEFT = 1;
    static final int RIGHT = 2;
    static final int SLIGHT_LEFT = 3;
    static final int SLIGHT_RIGHT = 4;
    static final int SHARP_LEFT = 5;
    static final int SHARP_RIGHT = 6;
    static final int U_TURN_LEFT = 7;
    static final int U_TURN_RIGHT = 8;
    static final int ROUNDABOUT = 9;
    static final int ROUNDABOUT_EXIT = 10;
    static final int EXIT_LEFT = 11;
    static final int EXIT_RIGHT = 12;
    private static final Icon[] CACHE = new Icon[13];

    private NavigationArrowIcon() {}

    public static Icon forInstruction(CharSequence instruction) {
        int direction = directionOf(instruction);
        synchronized (CACHE) {
            if (CACHE[direction] == null) CACHE[direction] = draw(direction);
            return CACHE[direction];
        }
    }

    // Phrases are Yandex Maps' own maneuver strings (ru/en); anything else, e.g. a street name, stays STRAIGHT.
    static int directionOf(CharSequence instruction) {
        if (instruction == null) return STRAIGHT;
        String s = instruction.toString().toLowerCase(Locale.ROOT).replace('ё', 'е');
        int l = firstOf(s, "налево", "левее", "влево", "left");
        int r = firstOf(s, "направо", "правее", "вправо", "right");
        boolean left = l < r;   // the first side mentioned wins
        boolean right = r < l;

        if (has(s, "разворот", "развернит", "u-turn", "u turn", "uturn")) return right ? U_TURN_RIGHT : U_TURN_LEFT;
        if (has(s, "выезд с кольца", "exit the roundabout", "leave the roundabout")) return ROUNDABOUT_EXIT;
        if (has(s, "кольцев", "кругов", "кольцо", "roundabout") || s.matches(".*\\d+-?(й|нші)? съезд.*")) return ROUNDABOUT;
        if (has(s, "съезд", "съезжайте", "exit", "ramp")) {
            if (left) return EXIT_LEFT;
            if (right) return EXIT_RIGHT;
        }
        if (has(s, "круто", "резко", "sharp")) {
            if (left) return SHARP_LEFT;
            if (right) return SHARP_RIGHT;
        }
        if (has(s, "левее", "правее", "держитесь", "slight", "keep", "bear")) {
            if (left) return SLIGHT_LEFT;
            if (right) return SLIGHT_RIGHT;
        }
        if (left) return LEFT;
        if (right) return RIGHT;
        return STRAIGHT;
    }

    private static boolean has(String s, String... words) {
        return firstOf(s, words) < Integer.MAX_VALUE;
    }

    private static int firstOf(String s, String... words) {
        int result = Integer.MAX_VALUE;
        for (String word : words) {
            int index = s.indexOf(word);
            if (index >= 0 && index < result) result = index;
        }
        return result;
    }

    private static Icon draw(int direction) {
        Bitmap bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(Color.WHITE);
        line.setStrokeWidth(11f);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStyle(Paint.Style.STROKE);

        // Right-hand maneuvers are the left ones mirrored.
        boolean mirror = direction == RIGHT || direction == SLIGHT_RIGHT || direction == SHARP_RIGHT
                || direction == U_TURN_RIGHT || direction == EXIT_RIGHT;
        if (mirror) {
            canvas.save();
            canvas.scale(-1f, 1f, 48f, 48f);
        }

        Path arrow = new Path();
        switch (direction) {
            case LEFT:
            case RIGHT:
                arrow.moveTo(66, 76);
                arrow.lineTo(66, 49);
                arrow.lineTo(25, 49);
                head(arrow, 25, 49, 180);
                break;
            case SLIGHT_LEFT:
            case SLIGHT_RIGHT:
                arrow.moveTo(58, 78);
                arrow.lineTo(58, 56);
                arrow.lineTo(30, 28);
                head(arrow, 30, 28, 225);
                break;
            case SHARP_LEFT:
            case SHARP_RIGHT:
                arrow.moveTo(64, 20);
                arrow.lineTo(64, 70);
                arrow.lineTo(28, 40);
                head(arrow, 28, 40, 220);
                break;
            case U_TURN_LEFT:
            case U_TURN_RIGHT:
                arrow.moveTo(66, 76);
                arrow.lineTo(66, 42);
                arrow.cubicTo(66, 12, 26, 12, 26, 42);
                arrow.lineTo(26, 64);
                head(arrow, 26, 64, 90);
                break;
            case EXIT_LEFT:
            case EXIT_RIGHT:
                arrow.moveTo(60, 80);
                arrow.lineTo(60, 18);
                arrow.moveTo(60, 58);
                arrow.lineTo(28, 30);
                head(arrow, 28, 30, 221);
                break;
            case ROUNDABOUT:
                canvas.drawArc(26, 22, 70, 66, 110, 320, false, line);
                arrow.moveTo(48, 66);
                arrow.lineTo(48, 82);
                head(arrow, 70, 44, -90);
                break;
            case ROUNDABOUT_EXIT:
                canvas.drawArc(22, 34, 62, 74, 300, 280, false, line);
                arrow.moveTo(52, 38);
                arrow.lineTo(74, 18);
                head(arrow, 74, 18, -42);
                break;
            default:
                arrow.moveTo(48, 78);
                arrow.lineTo(48, 24);
                head(arrow, 48, 24, 270);
                break;
        }
        canvas.drawPath(arrow, line);
        if (mirror) canvas.restore();

        Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
        badge.setColor(Color.rgb(230, 35, 42));
        canvas.drawCircle(77, 77, 16, badge);
        badge.setColor(Color.WHITE);
        badge.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        badge.setTextAlign(Paint.Align.CENTER);
        badge.setTextSize(18);
        canvas.drawText("Я", 77, 83, badge);
        return Icon.createWithBitmap(bitmap);
    }

    /** Arrow head at (x, y) pointing along angleDeg (screen coords: 0 = right, 90 = down). */
    private static void head(Path p, float x, float y, float angleDeg) {
        double a = Math.toRadians(angleDeg);
        double spread = Math.toRadians(140);
        float len = 17f;
        p.moveTo((float) (x + len * Math.cos(a + spread)), (float) (y + len * Math.sin(a + spread)));
        p.lineTo(x, y);
        p.lineTo((float) (x + len * Math.cos(a - spread)), (float) (y + len * Math.sin(a - spread)));
    }
}
