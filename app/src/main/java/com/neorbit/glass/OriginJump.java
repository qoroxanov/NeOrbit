package com.neorbit.glass;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/**
 * The jump OriginOS Studio uses: opens the launcher's own widget card for one of our widgets, where "Add" puts it on the
 * desktop. It needs the normal-level JUMP_ORIGIN permission. Parameters as in the Studio guide (used with permission).
 */
public final class OriginJump {

    private OriginJump() {}

    /** @return false when the launcher refused the jump (not an OriginOS launcher). */
    public static boolean start(Context ctx, Class<?> widget) {
        try {
            Uri jump = Uri.parse("vivo://com.bbk.launcher2/origin").buildUpon()
                    .appendQueryParameter("mainPkg", ctx.getPackageName())
                    .appendQueryParameter("pkg", ctx.getPackageName())
                    .appendQueryParameter("classname", widget.getName())
                    .appendQueryParameter("cmpType", "0")
                    .appendQueryParameter("locType", "1") // no searchKey: it would open the search instead of the card
                    .build();
            // CLEAR_TOP | MULTIPLE_TASK run onCreate again, so a 2nd, 3rd... widget in a row opens the card too
            ctx.startActivity(new Intent(Intent.ACTION_VIEW, jump).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_MULTIPLE_TASK));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
