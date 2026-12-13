package com.neorbit;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import java.util.Map;

import com.neorbit.ui.Localization;
import com.neorbit.ui.UiHelper;
import com.neorbit.ui.screens.AboutPhoneScreen;
import com.neorbit.ui.screens.AboutScreen;
import com.neorbit.ui.screens.CenterMenuScreen;
import com.neorbit.ui.screens.DynamicIslandScreen;
import com.neorbit.ui.screens.GoogleSearchScreen;
import com.neorbit.ui.screens.PowerMenuScreen;
import com.neorbit.ui.screens.RootActionsScreen;
import com.neorbit.ui.screens.SettingsScreen;
import com.neorbit.ui.screens.SystemFontScreen;
import com.neorbit.ui.screens.ShadeBlurScreen;
import com.neorbit.ui.screens.ClockScreen;

public class MainActivity extends AppCompatActivity {

    public interface ImageCallback {
        void onImage(Uri uri);
    }

    public interface FontCallback {
        void onFont(Uri uri);
    }

    public interface ThemeCallback {
        void onTheme(Uri uri);
    }

    private static final int REQ_PICK_IMAGE = 1001;
    private static final int REQ_PICK_FONT = 1002;
    private static final int REQ_EXPORT_SETTINGS = 1003;
    private static final int REQ_IMPORT_SETTINGS = 1004;
    private static final int REQ_PICK_THEME = 1005;
    private ImageCallback mImageCallback;
    private FontCallback mFontCallback;
    private ThemeCallback mThemeCallback;

    private SharedPreferences mPrefs;

    // Root & Navigation
    private FrameLayout mBtnNavAction;
    private ImageView mIvNavActionIcon;
    private TextView mTvToolbarTitle;

    // Bottom Navigation: home, modules, settings
    private static final int[] NAV_SCREENS = {0, 1, 2};
    private FrameLayout mNavBar;
    private View mNavIndicator;
    private final ImageView[] mNavTabs = new ImageView[3];

    // Screens
    private ScrollView mScreenHome;
    private com.neorbit.ui.neo.NeoHomeView mNeoHome;
    private ScrollView mScreenModules;
    private ScrollView mScreenSettings;
    private ScrollView mScreenIslandDetail;
    private ScrollView mScreenPowerDetail;
    private ScrollView mScreenCenterDetail;
    private ScrollView mScreenBannerDetail;
    private ScrollView mScreenActionsDetail;
    private ScrollView mScreenAboutDetail;
    private ScrollView mScreenGoogleDetail;
    private ScrollView mScreenFontDetail;
    private ScrollView mScreenShadeDetail;
    private ScrollView mScreenClockDetail;
    private ScrollView mScreenThemesDetail;
    private ScrollView mScreenBetaDetail;
    private ScrollView mScreenLangDetail;

    // Containers
    private LinearLayout mContainerSettings;
    private LinearLayout mContainerIslandDetail;
    private LinearLayout mContainerPowerDetail;
    private LinearLayout mContainerCenterDetail;
    private LinearLayout mContainerBannerDetail;
    private LinearLayout mContainerActionsDetail;
    private LinearLayout mContainerAboutDetail;
    private LinearLayout mContainerGoogleDetail;
    private LinearLayout mContainerFontDetail;
    private LinearLayout mContainerShadeDetail;
    private LinearLayout mContainerClockDetail;
    private LinearLayout mContainerThemesDetail;
    private LinearLayout mContainerBetaDetail;
    private LinearLayout mContainerLangDetail;

    private View mBrandLogo;

    // Modules views
    private LinearLayout mContainerModulesList;

    private static final class ModuleDef {
        final int screen;
        final int iconRes;
        final String titleKey;
        final String descKey;
        final String switchPrefKey;
        final boolean switchDefault;
        final boolean beta;
        ModuleDef(int screen, int iconRes, String titleKey, String descKey, String switchPrefKey, boolean switchDefault) {
            this(screen, iconRes, titleKey, descKey, switchPrefKey, switchDefault, false);
        }
        ModuleDef(int screen, int iconRes, String titleKey, String descKey, String switchPrefKey, boolean switchDefault, boolean beta) {
            this.beta = beta;
            this.screen = screen;
            this.iconRes = iconRes;
            this.titleKey = titleKey;
            this.descKey = descKey;
            this.switchPrefKey = switchPrefKey;
            this.switchDefault = switchDefault;
        }
    }

    private static final ModuleDef[] MODULES = {
            new ModuleDef(3, R.drawable.ic_island, "mod_island_title", "mod_island_desc", ConfigConstants.KEY_ISLAND_ENABLED, true),
            new ModuleDef(4, R.drawable.ic_power, "mod_power_title", "mod_power_desc", ConfigConstants.KEY_POWER_ENABLED, true),
            new ModuleDef(5, R.drawable.ic_center_menu, "mod_center_title", "mod_center_desc", ConfigConstants.KEY_CENTER_ENABLED, true),
            new ModuleDef(6, R.drawable.ic_banner, "mod_banner_title", "mod_banner_desc", ConfigConstants.KEY_ABOUT_PHONE_ENABLED, true),
            new ModuleDef(7, R.drawable.ic_terminal, "mod_actions_title", "mod_actions_desc", ConfigConstants.KEY_ACTIONS_ENABLED, true),
            new ModuleDef(9, R.drawable.ic_search, "mod_google_title", "mod_google_desc", ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true),
            new ModuleDef(11, R.drawable.ic_font, "mod_font_title", "mod_font_desc", ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false),
            new ModuleDef(12, R.drawable.ic_liquid_glass, "mod_shade_title", "mod_shade_desc", ConfigConstants.KEY_SHADE_BLUR_ENABLED, false),
            new ModuleDef(13, R.drawable.ic_clock, "mod_clock_title", "mod_clock_desc", ConfigConstants.KEY_CLOCK_SECONDS_ENABLED, false),
            new ModuleDef(14, R.drawable.ic_theme, "mod_customization_title", "mod_customization_desc", ConfigConstants.KEY_THEMES_ENABLED, true),
            new ModuleDef(15, R.drawable.ic_grid, "mod_beta_title", "mod_beta_desc", ConfigConstants.KEY_OOS7_GLASS, false),
    };

    // (navigation drawer removed)

    // Screen State:
    // 0 = Home, 1 = Modules, 2 = Settings, 3 = Island, 4 = Power, 5 = CenterMenu, 6 = Banner, 7 = Actions, 8 = About, 9 = Google, 10 = Liquid, 11 = Font
    private static int sLastScreen = 0;
    private int mCurrentScreen = 0;
    private int mPreviousNavScreen = 0;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(Localization.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        mPrefs = getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);

        // Initialize localization & ModuleStatus
        Localization.init(this);
        ModuleStatus.init(this);

        SettingsScreen.applyTheme(mPrefs.getString(SettingsScreen.PREF_UI_THEME, "system"));

        super.onCreate(savedInstanceState);
        getTheme().applyStyle(SettingsScreen.accentStyle(mPrefs.getString(SettingsScreen.PREF_ACCENT, "mono")), true);
        setContentView(R.layout.activity_main);

        initViews();
        applyLocalization();
        setupNavigation();
        setupModulesScreen();
        setupSettingsScreen();

        updateStatus();

        int targetScreen = mPrefs.getInt("last_screen", sLastScreen);
        if (savedInstanceState != null) {
            targetScreen = savedInstanceState.getInt("saved_screen", targetScreen);
        }
        showScreen(targetScreen);

        // The old and new package IDs have separate app storage. Import while NeOrigin is installed.
        new Thread(() -> {
            if (LegacyMigration.migrate(getApplicationContext())) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) recreate();
                });
            }
        }, "NeOrbit-LegacyMigration").start();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("saved_screen", mCurrentScreen);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void initViews() {
        mBtnNavAction = findViewById(R.id.btn_nav_action);
        mIvNavActionIcon = findViewById(R.id.iv_nav_action_icon);
        mBrandLogo = findViewById(R.id.iv_brand_logo);
        mTvToolbarTitle = findViewById(R.id.tv_toolbar_title);

        createNavBar();

        // Screens
        mScreenHome = findViewById(R.id.screen_home);
        mScreenModules = findViewById(R.id.screen_modules);
        mScreenSettings = findViewById(R.id.screen_settings);
        mScreenIslandDetail = findViewById(R.id.screen_island_detail);
        for (ScrollView screen : new ScrollView[]{mScreenHome, mScreenModules, mScreenSettings}) {
            int bottom = Math.round(92 * getResources().getDisplayMetrics().density);
            screen.setPadding(screen.getPaddingLeft(), screen.getPaddingTop(),
                    screen.getPaddingRight(), bottom);
            screen.setClipToPadding(false);
        }
        mScreenPowerDetail = findViewById(R.id.screen_power_detail);
        mScreenCenterDetail = findViewById(R.id.screen_center_detail);
        mScreenBannerDetail = findViewById(R.id.screen_banner_detail);
        mScreenActionsDetail = findViewById(R.id.screen_actions_detail);
        mScreenAboutDetail = findViewById(R.id.screen_about_detail);
        mScreenGoogleDetail = findViewById(R.id.screen_google_detail);
        mScreenFontDetail = findViewById(R.id.screen_font_detail);
        mScreenShadeDetail = findViewById(R.id.screen_shade_detail);
        mScreenClockDetail = findViewById(R.id.screen_clock_detail);
        mScreenThemesDetail = findViewById(R.id.screen_themes_detail);
        mScreenBetaDetail = findViewById(R.id.screen_beta_detail);
        mScreenLangDetail = findViewById(R.id.screen_lang_detail);

        // Containers
        mContainerSettings = findViewById(R.id.container_settings);
        mContainerIslandDetail = findViewById(R.id.container_island_detail);
        mContainerPowerDetail = findViewById(R.id.container_power_detail);
        mContainerCenterDetail = findViewById(R.id.container_center_detail);
        mContainerBannerDetail = findViewById(R.id.container_banner_detail);
        mContainerActionsDetail = findViewById(R.id.container_actions_detail);
        mContainerAboutDetail = findViewById(R.id.container_about_detail);
        mContainerGoogleDetail = findViewById(R.id.container_google_detail);
        mContainerFontDetail = findViewById(R.id.container_font_detail);
        mContainerShadeDetail = findViewById(R.id.container_shade_detail);
        mContainerClockDetail = findViewById(R.id.container_clock_detail);
        mContainerThemesDetail = findViewById(R.id.container_themes_detail);
        mContainerBetaDetail = findViewById(R.id.container_beta_detail);
        mContainerLangDetail = findViewById(R.id.container_lang_detail);

        // Modules
        mContainerModulesList = findViewById(R.id.container_modules_list);

        // Home is drawn in Compose
        mNeoHome = new com.neorbit.ui.neo.NeoHomeView(this);
        mNeoHome.setOpener(this::checkAndOpenScreen);
        mNeoHome.setOnEdit(this::editFavorites);
        mScreenHome.addView(mNeoHome, new android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void refreshHome() {
        if (mNeoHome == null) return;
        boolean active = ModuleStatus.isCoreActive(this);
        boolean installed = ModuleStatus.isCoreInstalled(this);
        String ver = ModuleStatus.getCoreVersion(this);
        int status;
        String kicker = Localization.get("home_status_label");
        String title;
        java.util.List<String> steps = new java.util.ArrayList<>();
        if (active) {
            status = 0;
            title = Localization.get("status_online_title");
        } else if (installed) {
            status = 1;
            title = Localization.get("status_pending_title", ver);
            steps.add(Localization.get("status_step1_pending"));
            steps.add(Localization.get("status_step2_pending"));
            steps.add(Localization.get("status_step3_pending"));
        } else {
            status = 2;
            title = Localization.get("status_offline_title");
            steps.add(Localization.get("status_step1"));
            steps.add(Localization.get("status_step2"));
            steps.add(Localization.get("status_step3"));
        }
        java.util.List<com.neorbit.ui.neo.HomeTile> tiles = new java.util.ArrayList<>();
        java.util.Set<String> favorites = favoriteScreens();
        for (ModuleDef def : MODULES) {
            if (!favorites.contains(String.valueOf(def.screen))) continue;
            tiles.add(new com.neorbit.ui.neo.HomeTile(def.screen,
                    def.iconRes, Localization.get(def.titleKey)));
        }
        mNeoHome.setHomeState(new com.neorbit.ui.neo.HomeState(status, kicker, title, steps,
                Localization.get("section_available_modules"), Localization.get("home_edit"), tiles));
    }

    private static final String PREF_HOME_FAVORITES = "home_favorites";

    private java.util.Set<String> favoriteScreens() {
        return new java.util.HashSet<>(java.util.Arrays.asList(
                mPrefs.getString(PREF_HOME_FAVORITES, "3,4,5,6").split(",")));
    }

    private void editFavorites() {
        java.util.Set<String> chosen = favoriteScreens();
        String[] names = new String[MODULES.length];
        boolean[] checked = new boolean[MODULES.length];
        for (int i = 0; i < MODULES.length; i++) {
            names[i] = Localization.get(MODULES[i].titleKey);
            checked[i] = chosen.contains(String.valueOf(MODULES[i].screen));
        }
        // the Material builder takes its checkbox color from our theme, the platform one does not
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(Localization.get("section_available_modules"))
                .setMultiChoiceItems(names, checked, (d, which, on) -> checked[which] = on)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    StringBuilder ids = new StringBuilder();
                    for (int i = 0; i < MODULES.length; i++) {
                        if (checked[i]) ids.append(MODULES[i].screen).append(',');
                    }
                    mPrefs.edit().putString(PREF_HOME_FAVORITES, ids.toString()).apply();
                    refreshHome();
                })
                .setNegativeButton(Localization.get("btn_cancel"), null)
                .show();
    }

    private void setupNavigation() {
        mBtnNavAction.setOnClickListener(v -> {
            if (isDetailScreen()) {
                if (mCurrentScreen == 3 && DynamicIslandScreen.handleBackPressed(this, mContainerIslandDetail, mPrefs, this::notifySettingsChanged)) {
                    return;
                }
                showScreen(mPreviousNavScreen);
            }
        });
    }

    private void checkAndOpenScreen(int screenIndex) {
        boolean canOpen = (screenIndex == 8) || ModuleStatus.isCoreActive(this) || ModuleStatus.isCoreInstalled(this);
        if (canOpen) {
            showScreen(screenIndex);
        } else {
            Toast.makeText(this, Localization.get("core_activate_prompt"), Toast.LENGTH_SHORT).show();
        }
    }

    private void setupModulesScreen() {
        // Module cards (home + list) are generated from the MODULES registry.
        populateModulesList(true);
    }

    private void populateModulesList(boolean enabled) {
        if (mContainerModulesList == null) return;
        mContainerModulesList.removeAllViews();
        for (ModuleDef def : MODULES) {
            final int screen = def.screen;
            final String prefKey = def.switchPrefKey;
            boolean checked = mPrefs.getBoolean(prefKey, def.switchDefault);
            View card = UiHelper.createModuleCard(
                    this, def.iconRes,
                    Localization.get(def.titleKey), Localization.get(def.descKey),
                    true, checked, enabled, def.beta,
                    v -> checkAndOpenScreen(screen),
                    (btn, isChecked) -> {
                        mPrefs.edit().putBoolean(prefKey, isChecked).apply();
                        notifySettingsChanged();
                    });
            // Dim cards when the core is unavailable so it's visually clear nothing is active.
            card.setAlpha(enabled ? 1f : 0.45f);
            mContainerModulesList.addView(card);
        }
    }

    private void setupSettingsScreen() {
        SettingsScreen.build(this, mContainerSettings, mPrefs, () -> showScreen(8));
    }

    private void updateStatus() {
        boolean usable = ModuleStatus.isCoreActive(this) || ModuleStatus.isCoreInstalled(this);
        updateMasterSwitches(usable);
        if (!usable && isDetailScreen() && mCurrentScreen != 8) showScreen(0);
    }

    private void updateMasterSwitches(boolean enabled) {
        refreshHome();
        // Regenerate the data-driven cards so switch states reflect current prefs and availability.
        populateModulesList(enabled);
    }

    private View getScreenView(int screenIndex) {
        switch (screenIndex) {
            case 0: return mScreenHome;
            case 1: return mScreenModules;
            case 2: return mScreenSettings;
            case 3: return mScreenIslandDetail;
            case 4: return mScreenPowerDetail;
            case 5: return mScreenCenterDetail;
            case 6: return mScreenBannerDetail;
            case 7: return mScreenActionsDetail;
            case 8: return mScreenAboutDetail;
            case 9: return mScreenGoogleDetail;
            case 11: return mScreenFontDetail;
            case 12: return mScreenShadeDetail;
            case 13: return mScreenClockDetail;
            case 14: return mScreenThemesDetail;
            case 15: return mScreenBetaDetail;
            case 16: return mScreenLangDetail;
            default: return null;
        }
    }

    public void onLanguageChanged() {
        applyLocalization();
        updateStatus();
        showScreen(mCurrentScreen);
    }

    private void applyLocalization() {
        TextView header = findViewById(R.id.tv_hdr_modules);
        if (header != null) header.setText(Localization.get("section_modules"));
        // Regenerate data-driven module cards so their localized text updates on language change
        populateModulesList(ModuleStatus.isCoreActive(this) || ModuleStatus.isCoreInstalled(this));
    }

    public void showScreen(int screenIndex) {
        if (screenIndex != 0 && screenIndex != 2 && screenIndex != 8) {
            if (!ModuleStatus.isCoreInstalled(this) && !ModuleStatus.isCoreActive(this)) {
                Toast.makeText(this, Localization.get("core_activate_prompt"), Toast.LENGTH_SHORT).show();
                if (mCurrentScreen != 0) {
                    showScreen(0);
                }
                return;
            }
        }

        if (isNavScreen(mCurrentScreen)) {
            mPreviousNavScreen = mCurrentScreen;
        }

        mCurrentScreen = screenIndex;
        sLastScreen = screenIndex;
        if (mPrefs != null) {
            mPrefs.edit().putInt("last_screen", screenIndex).apply();
        }

        // Hide all screens
        mScreenHome.setVisibility(View.GONE);
        mScreenModules.setVisibility(View.GONE);
        mScreenSettings.setVisibility(View.GONE);
        mScreenIslandDetail.setVisibility(View.GONE);
        mScreenPowerDetail.setVisibility(View.GONE);
        mScreenCenterDetail.setVisibility(View.GONE);
        mScreenBannerDetail.setVisibility(View.GONE);
        mScreenActionsDetail.setVisibility(View.GONE);
        mScreenAboutDetail.setVisibility(View.GONE);
        if (mScreenGoogleDetail != null) mScreenGoogleDetail.setVisibility(View.GONE);
        if (mScreenFontDetail != null) mScreenFontDetail.setVisibility(View.GONE);
        if (mScreenShadeDetail != null) mScreenShadeDetail.setVisibility(View.GONE);
        if (mScreenClockDetail != null) mScreenClockDetail.setVisibility(View.GONE);
        if (mScreenThemesDetail != null) mScreenThemesDetail.setVisibility(View.GONE);
        if (mScreenBetaDetail != null) mScreenBetaDetail.setVisibility(View.GONE);
        if (mScreenLangDetail != null) mScreenLangDetail.setVisibility(View.GONE);

        // Back arrow everywhere but the three tabs
        if (isDetailScreen()) {
            mIvNavActionIcon.setImageResource(R.drawable.ic_arrow_back);
            mBtnNavAction.setVisibility(View.VISIBLE);
            mBrandLogo.setVisibility(View.GONE);
        } else {
            mBtnNavAction.setVisibility(View.GONE);
            mBrandLogo.setVisibility(screenIndex == 0 ? View.VISIBLE : View.GONE);
        }

        updateNavBar();

        View targetView = getScreenView(screenIndex);

        switch (screenIndex) {
            case 0: // Home
                refreshHome();
                mTvToolbarTitle.setText(Localization.get("app_name"));
                break;
            case 1: // Modules
                mTvToolbarTitle.setText(Localization.get("nav_modules"));
                break;
            case 2: // Settings
                mTvToolbarTitle.setText(Localization.get("settings_title"));
                SettingsScreen.build(this, mContainerSettings, mPrefs, () -> showScreen(8));
                break;
            case 3: // Dynamic Island Detail
                mTvToolbarTitle.setText(Localization.get("island_title"));
                DynamicIslandScreen.build(this, mContainerIslandDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 4: // PowerMenu++ Detail
                mTvToolbarTitle.setText(Localization.get("power_title"));
                PowerMenuScreen.build(this, mContainerPowerDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 5: // CenterMenu++ Detail
                mTvToolbarTitle.setText(Localization.get("cm_title"));
                CenterMenuScreen.build(this, mContainerCenterDetail, mPrefs);
                break;
            case 6: // AboutPhone Detail
                mTvToolbarTitle.setText(Localization.get("banner_title"));
                AboutPhoneScreen.build(this, mContainerBannerDetail);
                break;
            case 7: // Root Actions Detail
                mTvToolbarTitle.setText(Localization.get("actions_title"));
                RootActionsScreen.build(this, mContainerActionsDetail);
                break;
            case 8: // About Detail
                mTvToolbarTitle.setText(Localization.get("nav_about"));
                AboutScreen.build(this, mContainerAboutDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 9: // Google Search Detail
                mTvToolbarTitle.setText(Localization.get("google_title"));
                GoogleSearchScreen.build(this, mContainerGoogleDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 11: // System Font Detail
                mTvToolbarTitle.setText(Localization.get("font_title"));
                SystemFontScreen.build(this, mContainerFontDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 12: // Control Center Blur Detail
                mTvToolbarTitle.setText(Localization.get("shade_title"));
                ShadeBlurScreen.build(this, mContainerShadeDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 13: // Status Bar Clock Detail
                mTvToolbarTitle.setText(Localization.get("clock_title"));
                ClockScreen.build(this, mContainerClockDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 14: // NeCustomization Detail
                mTvToolbarTitle.setText(Localization.get("customization_title"));
                com.neorbit.ui.screens.NeCustomizationScreen.build(this, mContainerThemesDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 15: // Beta features
                mTvToolbarTitle.setText(Localization.get("beta_title"));
                com.neorbit.ui.screens.BetaScreen.build(this, mContainerBetaDetail, mPrefs, this::notifySettingsChanged);
                break;
            case 16: // Languages
                mTvToolbarTitle.setText(Localization.get("languages_title"));
                com.neorbit.ui.screens.LanguageScreen.build(this, mContainerLangDetail, mPrefs);
                break;
        }

        // one fade, started after the new page is laid out so building it does not eat the first frames
        if (targetView != null) {
            targetView.animate().cancel();
            targetView.setVisibility(View.VISIBLE);
            targetView.setAlpha(0f);
            targetView.post(() -> targetView.animate()
                    .alpha(1f)
                    .setDuration(220)
                    .setInterpolator(UiHelper.EASE)
                    .start());
        }
    }

    private boolean isNavScreen(int screen) {
        return screen >= 0 && screen <= 2;
    }

    private boolean isDetailScreen() {
        return mCurrentScreen >= 3;
    }

    /** Floating bar; a white circle slides under the selected tab. */
    private void createNavBar() {
        float density = getResources().getDisplayMetrics().density;
        int size = Math.round(48 * density);
        mNavBar = new FrameLayout(this);
        GradientDrawable background = new GradientDrawable();
        background.setColor(UiHelper.panel(this));
        background.setCornerRadius(28 * density);
        mNavBar.setBackground(background);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(getColor(R.color.on_panel));
        mNavIndicator = new View(this);
        mNavIndicator.setBackground(circle);
        mNavBar.addView(mNavIndicator, new FrameLayout.LayoutParams(size, size, Gravity.CENTER_VERTICAL | Gravity.START));
        LinearLayout row = new LinearLayout(this);
        int[] icons = {R.drawable.ic_home, R.drawable.ic_grid, R.drawable.ic_settings};
        for (int i = 0; i < 3; i++) {
            final int screen = NAV_SCREENS[i];
            ImageView tab = new ImageView(this);
            tab.setImageResource(icons[i]);
            int pad = Math.round(12 * density);
            tab.setPadding(pad, pad, pad, pad);
            tab.setOnClickListener(v -> {
                if (screen != mCurrentScreen) showScreen(screen);
            });
            UiHelper.pressable(tab);
            FrameLayout cell = new FrameLayout(this);
            cell.addView(tab, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
            row.addView(cell, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
            mNavTabs[i] = tab;
        }
        mNavBar.addView(row, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // the circle's place depends on the bar width, known only after layout
        mNavBar.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) v.post(() -> moveNavIndicator(false));
        });
        FrameLayout frame = findViewById(R.id.content_frame);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, Math.round(72 * density), Gravity.BOTTOM);
        int margin = Math.round(20 * density);
        params.setMargins(margin, 0, margin, Math.round(12 * density));
        frame.addView(mNavBar, params);
    }

    private void moveNavIndicator(boolean animate) {
        for (int i = 0; i < 3; i++) {
            if (mCurrentScreen != NAV_SCREENS[i] || mNavBar.getWidth() == 0) continue;
            float cell = mNavBar.getWidth() / 3f;
            float x = cell * i + (cell - mNavIndicator.getLayoutParams().width) / 2f;
            mNavIndicator.animate().cancel();
            if (animate) {
                mNavIndicator.animate().translationX(x).setDuration(380).setInterpolator(UiHelper.EASE).start();
            } else {
                mNavIndicator.setTranslationX(x);
            }
        }
    }

    private void updateNavBar() {
        String[] names = {"nav_home", "nav_modules", "nav_settings"};
        for (int i = 0; i < 3; i++) {
            boolean selected = mCurrentScreen == NAV_SCREENS[i];
            ImageView tab = mNavTabs[i];
            tab.setContentDescription(Localization.get(names[i]));
            tab.setSelected(selected);
            tab.setColorFilter(selected ? UiHelper.panel(this) : getColor(R.color.on_panel));
            tab.animate().alpha(selected ? 1f : 0.55f).setDuration(250).start();
        }
        moveNavIndicator(true);
        boolean show = !isDetailScreen();
        if (show != (mNavBar.getVisibility() == View.VISIBLE)) {
            float away = UiHelper.dp(this, 96);
            mNavBar.animate().cancel();
            if (show) {
                mNavBar.setVisibility(View.VISIBLE);
                mNavBar.setTranslationY(away);
                mNavBar.animate().translationY(0f).withEndAction(null).setDuration(320).setInterpolator(UiHelper.EASE).start();
            } else {
                mNavBar.animate().translationY(away).setDuration(200)
                        .withEndAction(() -> mNavBar.setVisibility(View.GONE)).start();
            }
        }
    }

    public void pickImage(ImageCallback callback) {
        mImageCallback = callback;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, Localization.get("picker_image")), REQ_PICK_IMAGE);
    }

    public void pickFontFile(FontCallback callback) {
        mFontCallback = callback;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"font/*", "font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"});
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, Localization.get("picker_font")), REQ_PICK_FONT);
    }

    public void pickThemeFile(ThemeCallback callback) {
        mThemeCallback = callback;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"});
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, Localization.get("picker_theme")), REQ_PICK_THEME);
    }


    public void exportSettings() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "neorbit_settings.json");
        try {
            startActivityForResult(intent, REQ_EXPORT_SETTINGS);
        } catch (Throwable t) {
            Toast.makeText(this, Localization.get("backup_no_picker"), Toast.LENGTH_LONG).show();
        }
    }

    public void importSettings() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_IMPORT_SETTINGS);
        } catch (Throwable t) {
            Toast.makeText(this, Localization.get("backup_no_picker"), Toast.LENGTH_LONG).show();
        }
    }

    private Map<String, Object> getAllSettingsWithDefaults() {
        Map<String, Object> map = new java.util.LinkedHashMap<>();
        // 1. Master Module Switches
        map.put(ConfigConstants.KEY_ISLAND_ENABLED, true);
        map.put(ConfigConstants.KEY_POWER_ENABLED, true);
        map.put(ConfigConstants.KEY_CENTER_ENABLED, true);
        map.put(ConfigConstants.KEY_ABOUT_PHONE_ENABLED, true);
        map.put(ConfigConstants.KEY_ACTIONS_ENABLED, true);
        map.put(ConfigConstants.KEY_GOOGLE_SEARCH_ENABLED, true);
        map.put(ConfigConstants.KEY_LIQUID_GLASS_ENABLED, false);
        map.put(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false);
        map.put(ConfigConstants.KEY_SHADE_BLUR_ENABLED, false);
        map.put(ConfigConstants.KEY_CLOCK_SECONDS_ENABLED, false);

        // 2. Power Menu
        map.put(ConfigConstants.KEY_POWER_SLIDER_ENABLED, true);
        map.put(ConfigConstants.KEY_POWER_SLIDER_TEXT, ConfigConstants.DEFAULT_POWER_SLIDER_TEXT);
        map.put(ConfigConstants.KEY_POWER_SLIDER_BELOW_REBOOT, false);
        map.put(ConfigConstants.KEY_POWER_LONG_PRESS_ENABLED, true);
        map.put("power_spacing_enabled", true);
        map.put("power_tint_enabled", true);

        // 3. Dynamic Island - Music & Downloads
        map.put(ConfigConstants.KEY_ISLAND_ALLOW_ALL, true);
        map.put(ConfigConstants.KEY_ISLAND_ALLOW_LOCKSCREEN, true);
        map.put(ConfigConstants.KEY_ISLAND_ENABLED_PACKAGES, ConfigConstants.getDefaultPlayersSet());
        map.put(ConfigConstants.KEY_ISLAND_CUSTOM_PACKAGES, "");
        map.put(ConfigConstants.KEY_ISLAND_MUSIC_BLACKLIST, "");
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOADS_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_ALL, true);
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_PACKAGES, ConfigConstants.getDefaultDownloadPackagesSet());
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_CUSTOM, "");
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_BLACKLIST, "");
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_PERCENT_OUTSIDE, false);
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_SPEED_PILL, true);
        map.put(ConfigConstants.KEY_ISLAND_DOWNLOAD_EXIT_ANIM, true);

        // 4. Dynamic Island - Visual Styles & Glows
        map.put(ConfigConstants.KEY_ISLAND_RING_STYLE, 0);
        map.put(ConfigConstants.KEY_ISLAND_RING_THICKNESS, 0);
        map.put(ConfigConstants.KEY_ISLAND_EDGE_GLOW_STYLE, 0);
        map.put(ConfigConstants.KEY_ISLAND_EDGE_GLOW_WIDTH, 0);
        map.put(ConfigConstants.KEY_ISLAND_EDGE_GLOW_EXPANDED, true);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_STYLE, 0);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SIZE, 0);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_SPEED, 1);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ONLY_MUSIC, false);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_EXPANDED, true);
        map.put(ConfigConstants.KEY_ISLAND_SPOT_GLOW_ALPHA, 75);
        map.put(ConfigConstants.KEY_AOD_MUSIC_COVER, false);

        // 5. Dynamic Island - System Events
        map.put(ConfigConstants.KEY_ISLAND_TIMERS_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_BLUETOOTH_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_FLASHLIGHT_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_CHARGING_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_CALLS_ENABLED, true);
        map.put(ConfigConstants.KEY_DEBUG_LOG, false);
        map.put(ConfigConstants.KEY_ISLAND_TAXI_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_SMS_OTP_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_MESSAGES_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_LYRICS_ENABLED, false);
        map.put(ConfigConstants.KEY_ISLAND_LSPOSED_ENABLED, true);
        map.put(ConfigConstants.KEY_ISLAND_PRIVACY_ENABLED, true);

        // 6. Liquid Glass & Blur
        map.put(ConfigConstants.KEY_ENABLE_BLUR, false);
        map.put(ConfigConstants.KEY_ENABLE_LIQUID_GLASS, false);
        map.put(ConfigConstants.KEY_ENABLE_ISLAND_BLUR, false);
        map.put(ConfigConstants.KEY_RADIUS_SCALE, 100);
        map.put(ConfigConstants.KEY_ALPHA_SCALE, 100);
        map.put(ConfigConstants.KEY_BLUR_GLASS_OPACITY, 40);
        map.put(ConfigConstants.KEY_GLASS_BLUR_RADIUS_PX, 8);
        map.put(ConfigConstants.KEY_SHADE_BLUR_RADIUS, 150);

        // 7. Google Search & CTS
        map.put(ConfigConstants.KEY_GOOGLE_CTS_ENABLED, true);
        map.put(ConfigConstants.KEY_GOOGLE_CTS_HOME_HOLD, true);
        map.put(ConfigConstants.KEY_GOOGLE_CTS_GESTURE_HOLD, true);
        map.put(ConfigConstants.KEY_GOOGLE_POWER_ASSISTANT, true);

        // 8. App Interface Preferences
        map.put(SettingsScreen.PREF_UI_THEME, "system");
        map.put(SettingsScreen.PREF_ACCENT, "mono");
        map.put(PREF_HOME_FAVORITES, "3,4,5,6");
        map.put(SettingsScreen.PREF_LANG, Localization.LANG_RU);

        // Overlay with currently stored preferences
        if (mPrefs != null) {
            map.putAll(mPrefs.getAll());
        }
        return map;
    }

    private void writeSettingsTo(android.net.Uri uri) {
        try {
            org.json.JSONObject root = new org.json.JSONObject();
            Map<String, Object> allSettings = getAllSettingsWithDefaults();

            for (Map.Entry<String, Object> e : allSettings.entrySet()) {
                String key = e.getKey();
                Object v = e.getValue();
                if (key == null || v == null) continue;
                // Skip transient/core-status keys that must not be restored
                if (key.startsWith("core_") || "last_screen".equals(key)) continue;

                org.json.JSONObject item = new org.json.JSONObject();
                if (v instanceof Boolean) {
                    item.put("t", "b");
                    item.put("v", (Boolean) v);
                } else if (v instanceof Integer) {
                    item.put("t", "i");
                    item.put("v", (Integer) v);
                } else if (v instanceof Long) {
                    item.put("t", "l");
                    item.put("v", (Long) v);
                } else if (v instanceof Float) {
                    item.put("t", "f");
                    item.put("v", (Float) v);
                } else if (v instanceof Double) {
                    item.put("t", "f");
                    item.put("v", ((Double) v).floatValue());
                } else if (v instanceof String) {
                    item.put("t", "s");
                    item.put("v", (String) v);
                } else if (v instanceof java.util.Set) {
                    item.put("t", "ss");
                    org.json.JSONArray arr = new org.json.JSONArray();
                    for (Object o : (java.util.Set<?>) v) arr.put(String.valueOf(o));
                    item.put("v", arr);
                } else continue;
                root.put(key, item);
            }

            java.io.OutputStream os = getContentResolver().openOutputStream(uri, "w");
            if (os == null) throw new java.io.IOException("null stream");
            os.write(root.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            os.flush();
            os.close();
            Toast.makeText(this, Localization.get("backup_export_ok"), Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, Localization.get("backup_export_fail") + " " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /** The type a backup value will be stored as, matching the branches in readSettingsFrom. */
    private static String backupTag(Object raw) {
        if (raw instanceof org.json.JSONObject) {
            String t = ((org.json.JSONObject) raw).optString("t", "");
            return "b".equals(t) || "i".equals(t) || "l".equals(t) || "f".equals(t) || "ss".equals(t) ? t : "s";
        }
        if (raw instanceof Boolean) return "b";
        if (raw instanceof Integer) return "i";
        if (raw instanceof Long) return "l";
        if (raw instanceof Double) return "f";
        if (raw instanceof org.json.JSONArray) return "ss";
        boolean flag = "true".equalsIgnoreCase(String.valueOf(raw)) || "false".equalsIgnoreCase(String.valueOf(raw));
        return flag ? "b" : "s";
    }

    private void readSettingsFrom(android.net.Uri uri) {
        try {
            java.io.InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) throw new java.io.IOException("null stream");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            org.json.JSONObject root = new org.json.JSONObject(new String(bos.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));

            Map<String, Object> known = getAllSettingsWithDefaults();
            SharedPreferences.Editor ed = mPrefs.edit();
            java.util.Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (key.startsWith("core_") || "last_screen".equals(key)) continue;

                Object raw = root.get(key);
                if (!BackupTypes.matches(known.get(key), backupTag(raw))) continue;
                if (raw instanceof org.json.JSONObject) {
                    org.json.JSONObject item = (org.json.JSONObject) raw;
                    String t = item.optString("t", "");
                    if ("b".equals(t)) {
                        ed.putBoolean(key, item.optBoolean("v", false));
                    } else if ("i".equals(t)) {
                        ed.putInt(key, item.optInt("v", 0));
                    } else if ("l".equals(t)) {
                        ed.putLong(key, item.optLong("v", 0L));
                    } else if ("f".equals(t)) {
                        ed.putFloat(key, (float) item.optDouble("v", 0.0));
                    } else if ("ss".equals(t)) {
                        org.json.JSONArray arr = item.optJSONArray("v");
                        java.util.HashSet<String> set = new java.util.HashSet<>();
                        if (arr != null) {
                            for (int k = 0; k < arr.length(); k++) set.add(arr.getString(k));
                        }
                        ed.putStringSet(key, set);
                    } else {
                        ed.putString(key, item.optString("v", ""));
                    }
                } else if (raw instanceof Boolean) {
                    ed.putBoolean(key, (Boolean) raw);
                } else if (raw instanceof Integer) {
                    ed.putInt(key, (Integer) raw);
                } else if (raw instanceof Long) {
                    ed.putLong(key, (Long) raw);
                } else if (raw instanceof Double) {
                    ed.putFloat(key, ((Double) raw).floatValue());
                } else if (raw instanceof org.json.JSONArray) {
                    org.json.JSONArray arr = (org.json.JSONArray) raw;
                    java.util.HashSet<String> set = new java.util.HashSet<>();
                    for (int k = 0; k < arr.length(); k++) set.add(arr.getString(k));
                    ed.putStringSet(key, set);
                } else if (raw instanceof String) {
                    String str = (String) raw;
                    if ("true".equalsIgnoreCase(str)) {
                        ed.putBoolean(key, true);
                    } else if ("false".equalsIgnoreCase(str)) {
                        ed.putBoolean(key, false);
                    } else {
                        ed.putString(key, str);
                    }
                }
            }
            ed.commit();

            // Re-apply theme/language and refresh everything
            SettingsScreen.applyTheme(mPrefs.getString(SettingsScreen.PREF_UI_THEME, "system"));
            notifySettingsChanged();
            updateMasterSwitches(ModuleStatus.isCoreActive(this) || ModuleStatus.isCoreInstalled(this));
            Toast.makeText(this, Localization.get("backup_import_ok"), Toast.LENGTH_SHORT).show();
            recreate();
        } catch (Throwable t) {
            Toast.makeText(this, Localization.get("backup_import_fail") + " " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (mImageCallback != null) {
                mImageCallback.onImage(data.getData());
            }
        } else if (requestCode == REQ_PICK_FONT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (mFontCallback != null) {
                mFontCallback.onFont(data.getData());
            }
        } else if (requestCode == REQ_PICK_THEME && resultCode == RESULT_OK && data != null && data.getData() != null) {
            if (mThemeCallback != null) {
                mThemeCallback.onTheme(data.getData());
            }
        } else if (requestCode == REQ_EXPORT_SETTINGS && resultCode == RESULT_OK && data != null && data.getData() != null) {
            writeSettingsTo(data.getData());
        } else if (requestCode == REQ_IMPORT_SETTINGS && resultCode == RESULT_OK && data != null && data.getData() != null) {
            readSettingsFrom(data.getData());
        }
    }

    private void notifySettingsChanged() {
        try {
            Context deCtx = isDeviceProtectedStorage() ? this : createDeviceProtectedStorageContext();
            if (deCtx != null && mPrefs != null) {
                SharedPreferences dePrefs = deCtx.getSharedPreferences(ConfigConstants.PREFS_NAME, MODE_PRIVATE);
                SharedPreferences.Editor deEditor = dePrefs.edit();
                deEditor.clear();
                for (Map.Entry<String, ?> entry : mPrefs.getAll().entrySet()) {
                    Object val = entry.getValue();
                    if (val instanceof Boolean) deEditor.putBoolean(entry.getKey(), (Boolean) val);
                    else if (val instanceof Integer) deEditor.putInt(entry.getKey(), (Integer) val);
                    else if (val instanceof Long) deEditor.putLong(entry.getKey(), (Long) val);
                    else if (val instanceof Float) deEditor.putFloat(entry.getKey(), (Float) val);
                    else if (val instanceof String) deEditor.putString(entry.getKey(), (String) val);
                    else if (val instanceof java.util.Set) {
                        java.util.HashSet<String> set = new java.util.HashSet<>();
                        for (Object o : (java.util.Set<?>) val) set.add(String.valueOf(o));
                        deEditor.putStringSet(entry.getKey(), set);
                    }
                }
                deEditor.commit();
            }
        } catch (Throwable ignored) {}
        try {
            getContentResolver().notifyChange(ConfigConstants.CONTENT_URI, null);
            Intent intent = new Intent(ConfigConstants.ACTION_SETTINGS_CHANGED);
            sendBroadcast(intent);
        } catch (Throwable ignored) {}
    }

    @Override
    public void onBackPressed() {
        if (mCurrentScreen == 3 && DynamicIslandScreen.handleBackPressed(this, mContainerIslandDetail, mPrefs, this::notifySettingsChanged)) {
            return;
        } else if (isDetailScreen()) {
            showScreen(mPreviousNavScreen);
        } else if (mCurrentScreen != 0) {
            showScreen(0);
        } else {
            super.onBackPressed();
        }
    }
}
