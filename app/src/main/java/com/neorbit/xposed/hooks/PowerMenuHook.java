package com.neorbit.xposed.hooks;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.neorbit.ConfigConstants;
import com.neorbit.xposed.ConfigReader;
import com.neorbit.xposed.SoftRebootExecutor;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class PowerMenuHook {

    private static final String TAG = "NeOrigin-PowerMenu";
    private static final String TARGET_DIALOG_CLASS =
            "com.vivo.systemuiplugin.systemui.statusbar.globalactions.VivoShutdownActionDialog";

    private static volatile boolean sIsDialogHooked = false;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        Class<?> dialogCls = XposedHelpers.findClassIfExists(TARGET_DIALOG_CLASS, lpparam.classLoader);
        if (dialogCls != null) {
            hookShutdownDialog(dialogCls);
        } else {
            XposedHelpers.findAndHookMethod(ClassLoader.class, "loadClass", String.class, boolean.class, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    if (sIsDialogHooked) return;
                    String className = (String) param.args[0];
                    if (TARGET_DIALOG_CLASS.equals(className)) {
                        Class<?> loadedClass = (Class<?>) param.getResult();
                        if (loadedClass != null) {
                            hookShutdownDialog(loadedClass);
                        }
                    }
                }
            });
        }
    }

    /** "Скрыть SOS": the SOS slider gives its place to the extra slider on short screens. */
    private static void hideSosIfAsked(Object dialog, Bundle conf) {
        if (conf == null || !conf.getBoolean(ConfigConstants.KEY_POWER_HIDE_SOS, false)) return;
        try {
            View root = (View) XposedHelpers.getObjectField(dialog, "mRootView");
            View sos = findByName(root, "vivo_sos_view_root");
            if (sos != null) sos.setVisibility(View.GONE);
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": hide SOS failed: " + t);
        }
    }

    /** Finds a view by its resource entry name, whichever package's resources it was inflated from. */
    static View findByName(View root, String name) {
        if (root == null) return null;
        for (String pkg : new String[]{root.getContext().getPackageName(), "com.vivo.systemuiplugin", "com.android.systemui"}) {
            int id = root.getResources().getIdentifier(name, "id", pkg);
            View v = id != 0 ? root.findViewById(id) : null;
            if (v != null) return v;
        }
        if (root.getId() != View.NO_ID) {
            try {
                if (name.equals(root.getResources().getResourceEntryName(root.getId()))) return root;
            } catch (Throwable ignored) {}
        }
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                View v = findByName(g.getChildAt(i), name);
                if (v != null) return v;
            }
        }
        return null;
    }

    private synchronized static void hookShutdownDialog(Class<?> dialogCls) {
        if (sIsDialogHooked) return;
        sIsDialogHooked = true;
        XposedBridge.log(TAG + ": VivoShutdownActionDialog detected. Installing Power Menu hooks...");

        try {
            // Hook enterAnimator to force mShowUpdate = true (reveals the 4th slider)
            XposedHelpers.findAndHookMethod(dialogCls, "enterAnimator", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Bundle conf = ConfigReader.reload(((Dialog) param.thisObject).getContext()); // fresh on every open
                    if (conf == null) conf = ConfigReader.getConfig(null);
                    boolean powerMaster = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_ENABLED, true);
                    boolean sliderEnabled = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
                    if (powerMaster) hideSosIfAsked(param.thisObject, conf);
                    if (powerMaster && sliderEnabled) {
                        XposedHelpers.setBooleanField(param.thisObject, "mShowUpdate", true);
                    } else if (powerMaster) {
                        XposedHelpers.setBooleanField(param.thisObject, "mShowUpdate", false);
                    }
                }
            });

            // Hook initDialogView to configure appearance, spacing, and long-press
            XposedHelpers.findAndHookMethod(dialogCls, "initDialogView", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) throws Throwable {
                    Bundle conf = ConfigReader.reload(((Dialog) param.thisObject).getContext());
                    if (conf == null) conf = ConfigReader.getConfig(null);
                    boolean powerMaster = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_ENABLED, true);
                    if (!powerMaster) return;
                    hideSosIfAsked(param.thisObject, conf);

                    boolean sliderEnabled = conf.getBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
                    boolean longPressEnabled = conf.getBoolean(ConfigConstants.KEY_POWER_LONG_PRESS_ENABLED, true);
                    String sliderText = conf.getString(ConfigConstants.KEY_POWER_SLIDER_TEXT, ConfigConstants.DEFAULT_POWER_SLIDER_TEXT);

                    boolean belowReboot = conf.getBoolean(ConfigConstants.KEY_POWER_SLIDER_BELOW_REBOOT, false);
                    boolean spacingEnabled = conf.getBoolean("power_spacing_enabled", true);
                    boolean tintEnabled = conf.getBoolean("power_tint_enabled", true);
                    boolean hideSos = conf.getBoolean(ConfigConstants.KEY_POWER_HIDE_SOS, false);

                    if (!sliderEnabled) {
                        // switch off: hide the 4th slider even if the system would show it
                        for (String f : new String[]{"mUpdateRoot", "mUpdateDesc"}) {
                            View v = (View) XposedHelpers.getObjectField(param.thisObject, f);
                            if (v != null) v.setVisibility(View.GONE);
                        }
                    }

                    if (sliderEnabled) {
                        TextView updateDesc = (TextView) XposedHelpers.getObjectField(param.thisObject, "mUpdateDesc");
                        if (updateDesc != null) {
                            updateDesc.setText(sliderText);
                        }

                        Object updateImg = XposedHelpers.getObjectField(param.thisObject, "mUpdateImageView");
                        if (tintEnabled && updateImg instanceof ImageView) { // on some builds it is a VivoSlideAnimFrameLayout
                            ((ImageView) updateImg).setColorFilter(Color.parseColor("#00E5FF"), PorterDuff.Mode.SRC_ATOP);
                        }

                        // Align the 4th slider
                        View rootView = (View) XposedHelpers.getObjectField(param.thisObject, "mRootView");
                        View updateRoot = (View) XposedHelpers.getObjectField(param.thisObject, "mUpdateRoot");
                        View shutdownRoot = (View) XposedHelpers.getObjectField(param.thisObject, "mShutdownRoot");
                        View rebootRoot = (View) XposedHelpers.getObjectField(param.thisObject, "mRebootRoot");

                        com.neorbit.xposed.FileDiag.dump("Pow-init", "proc=" + android.app.Application.getProcessName()
                                + " root=" + (rootView != null) + " update=" + (updateRoot != null) + " shutdown=" + (shutdownRoot != null)
                                + " reboot=" + (rebootRoot != null) + " sosFound=" + (findByName(rootView, "vivo_sos_view_root") != null)
                                + " below=" + belowReboot + " spacing=" + spacingEnabled + " hideSos=" + hideSos);
                        if (rootView != null && updateRoot != null && shutdownRoot != null && rebootRoot != null) {
                            rootView.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                                @Override
                                public void onGlobalLayout() {
                                    View sos = findByName(rootView, "vivo_sos_view_root");
                                    if (hideSos && sos != null && sos.getVisibility() != View.GONE) sos.setVisibility(View.GONE);
                                    if (shutdownRoot.getHeight() > 0 && rebootRoot.getHeight() > 0 && updateRoot.getHeight() > 0) {
                                        int rebootGap = rebootRoot.getTop() - shutdownRoot.getBottom();
                                        if (belowReboot) {
                                            int gap = rebootGap;
                                            // small screens (6.3"): the SOS slider sits right under reboot, so squeeze the gaps to fit
                                            if (sos != null && sos.getVisibility() == View.VISIBLE && sos.getHeight() > 0) {
                                                int free = sos.getTop() - rebootRoot.getBottom() - updateRoot.getHeight();
                                                int margin = updateRoot.getHeight() / 10;
                                                if (free < gap + margin) gap = Math.max(margin, free / 2);
                                            }
                                            float deltaY = (rebootRoot.getBottom() + gap) - updateRoot.getTop();
                                            updateRoot.setTranslationY(deltaY);
                                            if (updateDesc != null) {
                                                updateDesc.setTranslationY(deltaY);
                                            }
                                        } else if (spacingEnabled) {
                                            int currentUpdateGap = shutdownRoot.getTop() - updateRoot.getBottom();
                                            float deltaY = currentUpdateGap - rebootGap;
                                            if (deltaY > 0) {
                                                updateRoot.setTranslationY(deltaY);
                                                if (updateDesc != null) {
                                                    updateDesc.setTranslationY(deltaY);
                                                }
                                            }
                                        }
                                        // whatever placed it, the extra slider must not sit under SOS: push SOS down by the overlap
                                        if (sos != null && sos.getVisibility() == View.VISIBLE && updateRoot.getVisibility() == View.VISIBLE) {
                                            float updBottom = updateRoot.getBottom() + updateRoot.getTranslationY();
                                            float overlap = updBottom + rebootGap / 4f - sos.getTop();
                                            sos.setTranslationY(Math.max(0f, overlap));
                                        }
                                        com.neorbit.xposed.FileDiag.log("Pow-layout", "below=" + belowReboot + " spacing=" + spacingEnabled
                                                + " hideSos=" + hideSos + " sos=" + (sos == null ? "null" : sos.getTop() + "/vis" + sos.getVisibility() + "/ty" + sos.getTranslationY())
                                                + " shutdown=" + shutdownRoot.getTop() + "-" + shutdownRoot.getBottom()
                                                + " reboot=" + rebootRoot.getTop() + "-" + rebootRoot.getBottom()
                                                + " update=" + updateRoot.getTop() + "-" + updateRoot.getBottom() + "/ty" + updateRoot.getTranslationY()
                                                + " root=" + rootView.getHeight());
                                    }
                                }
                            });
                        }
                    }

                    if (longPressEnabled) {
                        View rebootImg = (View) XposedHelpers.getObjectField(param.thisObject, "mRebootImageView");
                        if (rebootImg != null) {
                            rebootImg.setOnLongClickListener(new View.OnLongClickListener() {
                                @Override
                                public boolean onLongClick(View v) {
                                    Toast.makeText(v.getContext(), "NeOrbit: Запуск Soft Reboot...", Toast.LENGTH_SHORT).show();
                                    SoftRebootExecutor.executeSoftReboot(v.getContext());
                                    return true;
                                }
                            });
                        }
                    }
                }
            });

            // Intercept updateAndShutdown when slider is pulled
            XposedHelpers.findAndHookMethod(dialogCls, "updateAndShutdown", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) throws Throwable {
                    Bundle conf = ConfigReader.getConfig(null);
                    boolean powerMaster = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_ENABLED, true);
                    boolean sliderEnabled = conf == null || conf.getBoolean(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
                    if (!powerMaster || !sliderEnabled) return;

                    param.setResult(null); // Cancel system updater
                    XposedBridge.log(TAG + ": Soft Reboot slider pulled!");

                    Context srCtx = null;
                    try {
                        Dialog dialog = (Dialog) param.thisObject;
                        srCtx = dialog.getContext();
                        dialog.dismiss();
                    } catch (Throwable ignored) {}

                    SoftRebootExecutor.executeSoftReboot(srCtx);
                }
            });

            XposedBridge.log(TAG + ": Power Menu hooks successfully installed!");
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed to install Power Menu hooks: " + t);
        }
    }
}
