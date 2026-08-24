package com.termux.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;

import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.termux.R;
import com.termux.app.models.UserAction;
import com.termux.app.ui.OysterSettingsView;
import com.termux.shared.activities.ReportActivity;
import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.android.AndroidUtils;
import com.termux.shared.file.FileUtils;
import com.termux.shared.interact.ShareUtils;
import com.termux.shared.models.ReportInfo;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxUtils;
import com.termux.shared.theme.NightMode;

public class SettingsActivity extends AppCompatActivity {

    public static final String EXTRA_OPEN_SSH_SETTINGS = "com.termux.app.extra.OPEN_SSH_SETTINGS";

    private OysterSettingsView mSettingsView;
    private final ActivityResultLauncher<String[]> mSshKeyPicker = registerForActivityResult(
        new ActivityResultContracts.OpenDocument(), uri -> {
            if (mSettingsView != null) mSettingsView.onSshKeySelected(uri);
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppCompatActivityUtils.setNightMode(this, NightMode.getAppNightMode().getName(), true);
        setContentView(R.layout.activity_settings);

        mSettingsView = findViewById(R.id.settings);
        mSettingsView.setOnCloseListener(this::finish);
        mSettingsView.setOnAboutListener(this::openAbout);
        mSettingsView.setOnDonateListener(() -> ShareUtils.openUrl(this, TermuxConstants.TERMUX_DONATE_URL));
        mSettingsView.setOnImportSshKeyListener(() -> mSshKeyPicker.launch(new String[]{"*/*"}));
        if (getIntent().getBooleanExtra(EXTRA_OPEN_SSH_SETTINGS, false)) mSettingsView.openSshSettings();
    }

    @Override
    public void onBackPressed() {
        if (mSettingsView == null || !mSettingsView.navigateBack()) super.onBackPressed();
    }

    private void openAbout() {
        new Thread(() -> {
            StringBuilder about = new StringBuilder();
            about.append(TermuxUtils.getAppInfoMarkdownString(this, TermuxUtils.AppInfoMode.TERMUX_AND_PLUGIN_PACKAGES));
            about.append("\n\n").append(AndroidUtils.getDeviceInfoMarkdownString(this, true));
            about.append("\n\n").append(TermuxUtils.getImportantLinksMarkdownString(this));

            String action = UserAction.ABOUT.getName();
            ReportInfo reportInfo = new ReportInfo(action,
                TermuxConstants.TERMUX_APP.TERMUX_SETTINGS_ACTIVITY_NAME, "About");
            reportInfo.setReportString(about.toString());
            reportInfo.setReportSaveFileLabelAndPath(action, Environment.getExternalStorageDirectory() + "/" +
                FileUtils.sanitizeFileName(TermuxConstants.TERMUX_APP_NAME + "-" + action + ".log", true, true));
            ReportActivity.startReportActivity(this, reportInfo);
        }).start();
    }

}
