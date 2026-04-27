package com.yasiru.flashlight;

import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;

public class MainActivity extends AppCompatActivity {

    private static final int TAB_LIGHT = 0;
    private static final int TAB_SETTING = 1;
    private static final String TAG_LIGHT = "tab_light";
    private static final String TAG_SETTING = "tab_setting";

    private LinearLayout menuLight;
    private LinearLayout menuSetting;
    private ImageView iconLight;
    private ImageView iconSetting;
    private TextView textLight;
    private TextView textSetting;

    private int activeColor;
    private int inactiveColor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        activeColor = ContextCompat.getColor(this, R.color.nav_active);
        inactiveColor = ContextCompat.getColor(this, R.color.nav_inactive);
        applySystemBarStyle();

        if (savedInstanceState == null) {
            selectTab(TAB_LIGHT);
        }

        menuLight.setOnClickListener(v -> selectTab(TAB_LIGHT));
        menuSetting.setOnClickListener(v -> selectTab(TAB_SETTING));
    }

    private void initViews() {
        menuLight = findViewById(R.id.menuLight);
        menuSetting = findViewById(R.id.menuSetting);

        iconLight = findViewById(R.id.iconLight);
        iconSetting = findViewById(R.id.iconSetting);

        textLight = findViewById(R.id.textLight);
        textSetting = findViewById(R.id.textSetting);
    }

    private void applySystemBarStyle() {
        int backgroundColor = ContextCompat.getColor(this, R.color.screen_background);
        getWindow().setStatusBarColor(backgroundColor);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getWindow().setNavigationBarColor(backgroundColor);
        }
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(false);
            controller.setAppearanceLightNavigationBars(false);
        }
    }

    private void selectTab(int tab) {
        Fragment light = getOrCreateFragment(TAG_LIGHT, FragmentLight::new);
        Fragment setting = getOrCreateFragment(TAG_SETTING, FragmentSetting::new);
        Fragment target = tab == TAB_SETTING ? setting : light;

        getSupportFragmentManager().beginTransaction()
                .hide(light)
                .hide(setting)
                .show(target)
                .commit();

        updateNavColors(tab);
    }

    private Fragment getOrCreateFragment(String tag, FragmentFactory factory) {
        Fragment fragment = getSupportFragmentManager().findFragmentByTag(tag);
        if (fragment == null) {
            fragment = factory.create();
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.fragmentContainer, fragment, tag)
                    .hide(fragment)
                    .commitNow();
        }
        return fragment;
    }

    private void updateNavColors(int activeTab) {
        setTabState(iconLight, textLight, activeTab == TAB_LIGHT);
        setTabState(iconSetting, textSetting, activeTab == TAB_SETTING);
    }

    private void setTabState(ImageView icon, TextView text, boolean active) {
        int color = active ? activeColor : inactiveColor;
        icon.setImageTintList(ColorStateList.valueOf(color));
        text.setTextColor(color);
    }

    private interface FragmentFactory {
        Fragment create();
    }
}
