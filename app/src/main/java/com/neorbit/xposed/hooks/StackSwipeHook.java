package com.neorbit.xposed.hooks;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;

import com.neorbit.xposed.FileDiag;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Swipe our stack widget to page it: left or up is the next card, right or down the previous one. A widget never
 * receives gestures itself, so the launcher side watches the host view and sends the same broadcast as the arrows.
 * A swipe that starts on the widget therefore does not turn the home pages.
 */
public class StackSwipeHook {

    private static final String TAG = "StackSwipe";
    private static final ComponentName STACK = new ComponentName("com.neorbit", "com.neorbit.glass.GlassStackWidget");

    // one finger on one widget at a time, all on the launcher's UI thread
    private static float sDownX, sDownY;
    private static boolean sSwiping;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        XposedHelpers.findAndHookMethod(ViewGroup.class, "dispatchTouchEvent", MotionEvent.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (!(param.thisObject instanceof AppWidgetHostView)) return;
                try {
                    if (touch((AppWidgetHostView) param.thisObject, (MotionEvent) param.args[0])) param.setResult(true);
                } catch (Throwable t) {
                    FileDiag.log(TAG, "touch failed: " + t);
                }
            }
        });
    }

    /** True when the event belongs to a swipe and must not reach the widget's own buttons. */
    private static boolean touch(AppWidgetHostView host, MotionEvent e) {
        AppWidgetProviderInfo info = host.getAppWidgetInfo();
        if (info == null || !STACK.equals(info.provider)) return false;
        ViewParent parent = host.getParent();
        int slop = ViewConfiguration.get(host.getContext()).getScaledTouchSlop();
        float dx = e.getRawX() - sDownX, dy = e.getRawY() - sDownY;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                sDownX = e.getRawX();
                sDownY = e.getRawY();
                sSwiping = false;
                // the whole gesture is ours, or the launcher takes it for paging or search
                if (parent != null) parent.requestDisallowInterceptTouchEvent(true);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (sSwiping) return true;
                if (Math.max(Math.abs(dx), Math.abs(dy)) > slop) {
                    // release the pressed card and the launcher's long press first
                    MotionEvent cancel = MotionEvent.obtain(e);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    host.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    sSwiping = true;
                    return true;
                }
                return false;
            case MotionEvent.ACTION_UP:
                if (!sSwiping) return false;
                sSwiping = false;
                float travel = Math.abs(dx) > Math.abs(dy) ? dx : dy;
                if (Math.abs(travel) > 2 * slop) {
                    host.getContext().sendBroadcast(new Intent(travel < 0 ? "com.neorbit.glass.STACK_NEXT" : "com.neorbit.glass.STACK_PREV")
                            .setComponent(STACK)
                            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, host.getAppWidgetId()));
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                // our own cancel passes through here before sSwiping is set
                boolean ours = sSwiping;
                sSwiping = false;
                return ours;
            default:
                return sSwiping;
        }
    }
}
