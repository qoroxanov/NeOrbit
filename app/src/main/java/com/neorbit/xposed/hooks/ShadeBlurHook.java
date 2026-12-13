package com.neorbit.xposed.hooks;

import android.os.Bundle;

import com.neorbit.ConfigConstants;
import com.neorbit.xposed.ConfigReader;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class ShadeBlurHook {

    private static final String TAG = "NeOrigin-ShadeBlur";

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName) &&
            !"com.vivo.systemuiplugin".equals(lpparam.packageName)) {
            return;
        }

        try {
            Class<?> viewClass = XposedHelpers.findClassIfExists("android.view.View", lpparam.classLoader);
            if (viewClass != null) {
                XposedBridge.hookAllMethods(viewClass, "setMaterialBlurRadius", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            Bundle conf = ConfigReader.getConfig(null);
                            if (conf == null || !conf.getBoolean(ConfigConstants.KEY_SHADE_BLUR_ENABLED, false)) return;
                            int radiusPct = conf.getInt(ConfigConstants.KEY_SHADE_BLUR_RADIUS, 150);
                            float scale = radiusPct / 100f;
                            if (param.args.length > 0 && param.args[0] instanceof Number) {
                                float orig = ((Number) param.args[0]).floatValue();
                                // radius 0 crashes the vivo blur backend: keep at least 1px for a non-zero original
                                float v = orig > 0f ? Math.max(1f, orig * scale) : orig;
                                param.args[0] = param.args[0] instanceof Integer ? (Object) Math.round(v) : (Object) v;
                            }
                        } catch (Throwable ignored) {}
                    }
                });
            }
        } catch (Throwable t) {
            XposedBridge.log(TAG + ": Failed hooking setMaterialBlurRadius: " + t);
        }
    }
}
