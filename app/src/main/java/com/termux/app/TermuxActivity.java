package com.termux.app;

import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.system.Os;
import android.view.ContextMenu;
import android.view.ContextMenu.ContextMenuInfo;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.Toast;
import android.webkit.HttpAuthHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import com.termux.R;
import com.termux.app.api.file.FileReceiverActivity;
import com.termux.app.terminal.TermuxActivityRootView;
import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.app.terminal.io.TermuxTerminalExtraKeys;
import com.termux.app.ui.OysterExtraKeysBar;
import com.termux.app.ui.OysterHerdrBar;
import com.termux.app.ui.OysterHerdrTabItem;
import com.termux.app.ui.OysterHerdrWorkspaceItem;
import com.termux.app.ui.OysterRecentSession;
import com.termux.app.ui.OysterSessionItem;
import com.termux.app.ui.OysterSessionPickerView;
import com.termux.app.ui.OysterTopBarView;
import com.termux.app.ui.OysterFileExplorerView;
import com.termux.app.ui.OysterWebOption;
import com.termux.app.ssh.SshProfile;
import com.termux.app.ssh.SshProfileStore;
import com.termux.shared.activities.ReportActivity;
import com.termux.shared.activity.ActivityUtils;
import com.termux.shared.activity.media.AppCompatActivityUtils;
import com.termux.shared.data.IntentUtils;
import com.termux.shared.android.PermissionUtils;
import com.termux.shared.data.DataUtils;
import com.termux.shared.termux.TermuxConstants;
import com.termux.shared.termux.TermuxConstants.TERMUX_APP.TERMUX_ACTIVITY;
import com.termux.app.activities.HelpActivity;
import com.termux.app.activities.SettingsActivity;
import com.termux.shared.termux.crash.TermuxCrashUtils;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.app.terminal.io.TerminalToolbarViewPager;
import com.termux.app.terminal.TermuxTerminalViewClient;
import com.termux.shared.termux.interact.TextInputDialogUtils;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.TermuxUtils;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.shared.termux.settings.properties.TermuxAppSharedProperties;
import com.termux.shared.termux.theme.TermuxThemeUtils;
import com.termux.shared.theme.NightMode;
import com.termux.shared.view.ViewUtils;
import com.termux.shared.view.KeyboardUtils;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.terminal.TerminalColors;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.ColorUtils;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.viewpager.widget.ViewPager;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.termux.shared.interact.ShareUtils;
import com.termux.shared.shell.ShellUtils;
import com.termux.shared.termux.data.TermuxUrlUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A terminal emulator activity.
 * <p/>
 * See
 * <ul>
 * <li>http://www.mongrel-phones.com.au/default/how_to_make_a_local_service_and_bind_to_it_in_android</li>
 * <li>https://code.google.com/p/android/issues/detail?id=6426</li>
 * </ul>
 * about memory leaks.
 */
public final class TermuxActivity extends AppCompatActivity implements ServiceConnection {

    /**
     * The connection to the {@link TermuxService}. Requested in {@link #onCreate(Bundle)} with a call to
     * {@link #bindService(Intent, ServiceConnection, int)}, and obtained and stored in
     * {@link #onServiceConnected(ComponentName, IBinder)}.
     */
    TermuxService mTermuxService;

    /**
     * The {@link TerminalView} shown in  {@link TermuxActivity} that displays the terminal.
     */
    TerminalView mTerminalView;

    /**
     *  The {@link TerminalViewClient} interface implementation to allow for communication between
     *  {@link TerminalView} and {@link TermuxActivity}.
     */
    TermuxTerminalViewClient mTermuxTerminalViewClient;

    /**
     *  The {@link TerminalSessionClient} interface implementation to allow for communication between
     *  {@link TerminalSession} and {@link TermuxActivity}.
     */
    TermuxTerminalSessionActivityClient mTermuxTerminalSessionActivityClient;

    /**
     * Termux app shared preferences manager.
     */
    private TermuxAppSharedPreferences mPreferences;

    /**
     * Termux app SharedProperties loaded from termux.properties
     */
    private TermuxAppSharedProperties mProperties;

    /**
     * The root view of the {@link TermuxActivity}.
     */
    TermuxActivityRootView mTermuxActivityRootView;

    /**
     * The space at the bottom of {@link @mTermuxActivityRootView} of the {@link TermuxActivity}.
     */
    View mTermuxActivityBottomSpaceView;

    /**
     * The terminal extra keys view.
     */
    OysterExtraKeysBar mExtraKeysView;

    /**
     * The client for the {@link #mExtraKeysView}.
     */
    TermuxTerminalExtraKeys mTermuxTerminalExtraKeys;

    /**
     * The termux sessions list controller.
     */

    /**
     * The {@link TermuxActivity} broadcast receiver for various things like terminal style configuration changes.
     */
    private final BroadcastReceiver mTermuxActivityBroadcastReceiver = new TermuxActivityBroadcastReceiver();

    /**
     * The last toast shown, used cancel current toast before showing new in {@link #showToast(String, boolean)}.
     */
    Toast mLastToast;

    /**
     * If between onResume() and onStop(). Note that only one session is in the foreground of the terminal view at the
     * time, so if the session causing a change is not in the foreground it should probably be treated as background.
     */
    private boolean mIsVisible;

    /**
     * If onResume() was called after onCreate().
     */
    private boolean mIsOnResumeAfterOnCreate = false;

    /**
     * If activity was restarted like due to call to {@link #recreate()} after receiving
     * {@link TERMUX_ACTIVITY#ACTION_RELOAD_STYLE}, system dark night mode was changed or activity
     * was killed by android.
     */
    private boolean mIsActivityRecreated = false;

    /**
     * The {@link TermuxActivity} is in an invalid state and must not be run.
     */
    private boolean mIsInvalidState;

    private int mNavBarHeight;

    private float mTerminalToolbarDefaultHeight;

    private OysterTopBarView mSessionTabs;
    private OysterHerdrBar mHerdrBar;
    private OysterSessionPickerView mSessionPicker;
    private OysterFileExplorerView mFileExplorer;
    private WebView mWebView;
    private LinearProgressIndicator mWebProgress;
    private final Handler mCompanionHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService mCompanionExecutor = Executors.newSingleThreadExecutor();
    private final Map<String, CompanionTarget> mCompanionTargets = new ConcurrentHashMap<>();
    private final Map<String, Process> mCompanionTunnels = new ConcurrentHashMap<>();
    private final Map<String, List<OysterWebOption>> mPortalSuggestions = new ConcurrentHashMap<>();
    private final Map<String, Long> mLastCompanionDiscovery = new HashMap<>();
    private final Map<String, Long> mLastHerdrDiscovery = new HashMap<>();
    private final Map<String, String> mLastTailscaleCheck = new HashMap<>();
    private String mLoadedWebSession;
    private Runnable mPendingCompanionDetection;
    private Runnable mPendingHerdrDetection;
    private Runnable mPendingHerdrEventRefresh;
    private String mPendingHerdrFocusHandle;
    private String mPendingHerdrFocusWs;
    private String mPendingHerdrFocusTab;
    private Runnable mPendingHerdrFocusApply;
    private Process mHerdrEventProcess;
    private String mHerdrEventHandle;
    private String mHerdrEventPanes;
    private final Map<String, String> mHerdrPaneTabs = new HashMap<>();
    private volatile String mHerdrTargetHandle;
    private boolean mRestoringSessions;


    private static final int CONTEXT_MENU_SELECT_URL_ID = 0;
    private static final int CONTEXT_MENU_SHARE_TRANSCRIPT_ID = 1;
    private static final int CONTEXT_MENU_SHARE_SELECTED_TEXT = 10;
    private static final int CONTEXT_MENU_AUTOFILL_USERNAME = 11;
    private static final int CONTEXT_MENU_AUTOFILL_PASSWORD = 2;
    private static final int CONTEXT_MENU_RESET_TERMINAL_ID = 3;
    private static final int CONTEXT_MENU_KILL_PROCESS_ID = 4;
    private static final int CONTEXT_MENU_STYLING_ID = 5;
    private static final int CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON = 6;
    private static final int CONTEXT_MENU_HELP_ID = 7;
    private static final int CONTEXT_MENU_SETTINGS_ID = 8;
    private static final int CONTEXT_MENU_REPORT_ID = 9;

    private static final String ARG_ACTIVITY_RECREATED = "activity_recreated";

    private static final String LOG_TAG = "TermuxActivity";
    private static final String TAILSCALE_LOGIN_PREFIX = "https://login.tailscale.com/a/";
    private static final Pattern WRAPPED_TAILSCALE_LOGIN = Pattern.compile(
        "https://login\\.tailscale\\.com/a/[A-Za-z0-9_-]+(?:\\r?\\n[A-Za-z0-9_-]+)*");

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Logger.logDebug(LOG_TAG, "onCreate");
        mIsOnResumeAfterOnCreate = true;

        if (savedInstanceState != null)
            mIsActivityRecreated = savedInstanceState.getBoolean(ARG_ACTIVITY_RECREATED, false);

        // Delete ReportInfo serialized object files from cache older than 14 days
        ReportActivity.deleteReportInfoFilesOlderThanXDays(this, 14, false);

        // Load Termux app SharedProperties from disk
        mProperties = TermuxAppSharedProperties.getProperties();
        reloadProperties();

        setActivityTheme();

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_termux);

        // Load termux shared preferences
        // This will also fail if TermuxConstants.TERMUX_PACKAGE_NAME does not equal applicationId
        mPreferences = TermuxAppSharedPreferences.build(this, true);
        if (mPreferences == null) {
            // An AlertDialog should have shown to kill the app, so we don't continue running activity code
            mIsInvalidState = true;
            return;
        }

        setMargins();

        mTermuxActivityRootView = findViewById(R.id.activity_termux_root_view);
        mTermuxActivityRootView.setActivity(this);
        mTermuxActivityBottomSpaceView = findViewById(R.id.activity_termux_bottom_space_view);
        mTermuxActivityRootView.setOnApplyWindowInsetsListener(new TermuxActivityRootView.WindowInsetsListener());

        View content = findViewById(android.R.id.content);
        content.setOnApplyWindowInsetsListener((v, insets) -> {
            mNavBarHeight = insets.getSystemWindowInsetBottom();
            return insets;
        });

        if (mProperties.isUsingFullScreen()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        }

        setTermuxTerminalViewAndClients();

        setCompanionWebView();

        setFileExplorerView();

        setSessionTabsView();

        applySystemTerminalColors();

        setTerminalToolbarView();

        registerForContextMenu(mTerminalView);

        FileReceiverActivity.updateFileReceiverActivityComponentsState(this);

        try {
            // Start the {@link TermuxService} and make it run regardless of who is bound to it
            Intent serviceIntent = new Intent(this, TermuxService.class);
            startService(serviceIntent);

            // Attempt to bind to the service, this will call the {@link #onServiceConnected(ComponentName, IBinder)}
            // callback if it succeeds.
            if (!bindService(serviceIntent, this, 0))
                throw new RuntimeException("bindService() failed");
        } catch (Exception e) {
            Logger.logStackTraceWithMessage(LOG_TAG,"TermuxActivity failed to start TermuxService", e);
            Logger.showToast(this,
                getString(e.getMessage() != null && e.getMessage().contains("app is in background") ?
                    R.string.error_termux_service_start_failed_bg : R.string.error_termux_service_start_failed_general),
                true);
            mIsInvalidState = true;
            return;
        }

        // Send the {@link TermuxConstants#BROADCAST_TERMUX_OPENED} broadcast to notify apps that Termux
        // app has been opened.
        TermuxUtils.sendTermuxOpenedBroadcast(this);
    }

    @Override
    public void onStart() {
        super.onStart();

        Logger.logDebug(LOG_TAG, "onStart");

        if (mIsInvalidState) return;

        mIsVisible = true;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onStart();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onStart();

        if (getTerminalToolbarViewPager() != null)
            getTerminalToolbarViewPager().setVisibility(mPreferences.shouldShowTerminalToolbar() ? View.VISIBLE : View.GONE);

        if (mPreferences.isTerminalMarginAdjustmentEnabled())
            addTermuxActivityRootViewGlobalLayoutListener();

        registerTermuxActivityBroadcastReceiver();
    }

    @Override
    public void onResume() {
        super.onResume();

        Logger.logVerbose(LOG_TAG, "onResume");

        if (mIsInvalidState) return;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onResume();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onResume();

        onCurrentSessionChanged(getCurrentSession());

        // Check if a crash happened on last run of the app or if a plugin crashed and show a
        // notification with the crash details if it did
        TermuxCrashUtils.notifyAppCrashFromCrashLogFile(this, LOG_TAG);

        mIsOnResumeAfterOnCreate = false;
    }

    @Override
    protected void onStop() {
        super.onStop();

        Logger.logDebug(LOG_TAG, "onStop");

        if (mIsInvalidState) return;

        mIsVisible = false;

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onStop();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onStop();

        persistSessions();

        removeTermuxActivityRootViewGlobalLayoutListener();

        unregisterTermuxActivityBroadcastReceiver();
        getDrawer().closeDrawers();
    }

    @Override
    public void onDestroy() {
        Logger.logDebug(LOG_TAG, "onDestroy");

        if (mPendingCompanionDetection != null)
            mCompanionHandler.removeCallbacks(mPendingCompanionDetection);
        if (mPendingHerdrDetection != null)
            mCompanionHandler.removeCallbacks(mPendingHerdrDetection);
        if (mPendingHerdrEventRefresh != null)
            mCompanionHandler.removeCallbacks(mPendingHerdrEventRefresh);
        mHerdrTargetHandle = null;
        stopHerdrEvents();
        for (Process tunnel : mCompanionTunnels.values()) tunnel.destroy();
        mCompanionTunnels.clear();
        mCompanionExecutor.shutdownNow();
        if (mWebView != null) {
            rememberCurrentWebPage();
            mWebView.stopLoading();
            mWebView.destroy();
            mWebView = null;
        }

        super.onDestroy();

        if (mIsInvalidState) return;

        if (mTermuxService != null) {
            // Do not leave service and session clients with references to activity.
            mTermuxService.unsetTermuxTerminalSessionClient();
            mTermuxService = null;
        }

        try {
            unbindService(this);
        } catch (Exception e) {
            // ignore.
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle savedInstanceState) {
        Logger.logVerbose(LOG_TAG, "onSaveInstanceState");

        super.onSaveInstanceState(savedInstanceState);
        savedInstanceState.putBoolean(ARG_ACTIVITY_RECREATED, true);
    }





    /**
     * Part of the {@link ServiceConnection} interface. The service is bound with
     * {@link #bindService(Intent, ServiceConnection, int)} in {@link #onCreate(Bundle)} which will cause a call to this
     * callback method.
     */
    @Override
    public void onServiceConnected(ComponentName componentName, IBinder service) {
        Logger.logDebug(LOG_TAG, "onServiceConnected");

        mTermuxService = ((TermuxService.LocalBinder) service).service;

        applySystemTerminalColors();

        setTermuxSessionsListView();

        final Intent intent = getIntent();
        setIntent(null);

        if (mTermuxService.isTermuxSessionsEmpty()) {
            if (mIsVisible) {
                TermuxInstaller.setupBootstrapIfNeeded(TermuxActivity.this, () -> {
                    if (mTermuxService == null) return; // Activity might have been destroyed.
                    try {
                        boolean launchFailsafe = false;
                        if (intent != null && intent.getExtras() != null) {
                            launchFailsafe = intent.getExtras().getBoolean(TERMUX_ACTIVITY.EXTRA_FAILSAFE_SESSION, false);
                        }
                        if (!restoreSessions())
                            mTermuxTerminalSessionActivityClient.addNewSession(launchFailsafe, null);
                        installBundledHerdrIfMissing();
                    } catch (WindowManager.BadTokenException e) {
                        // Activity finished - ignore.
                    }
                });
            } else {
                // The service connected while not in foreground - just bail out.
                finishActivityIfNotFinishing();
            }
        } else {
            // If termux was started from launcher "New session" shortcut and activity is recreated,
            // then the original intent will be re-delivered, resulting in a new session being re-added
            // each time.
            if (!mIsActivityRecreated && intent != null && Intent.ACTION_RUN.equals(intent.getAction())) {
                // Android 7.1 app shortcut from res/xml/shortcuts.xml.
                boolean isFailSafe = intent.getBooleanExtra(TERMUX_ACTIVITY.EXTRA_FAILSAFE_SESSION, false);
                mTermuxTerminalSessionActivityClient.addNewSession(isFailSafe, null);
            } else {
                mTermuxTerminalSessionActivityClient.setCurrentSession(mTermuxTerminalSessionActivityClient.getCurrentStoredSessionOrLast());
            }
        }

        // Update the {@link TerminalSession} and {@link TerminalEmulator} clients.
        mTermuxService.setTermuxTerminalSessionClient(mTermuxTerminalSessionActivityClient);
        installBundledHerdrIfMissing();
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        Logger.logDebug(LOG_TAG, "onServiceDisconnected");

        // Respect being stopped from the {@link TermuxService} notification action.
        finishActivityIfNotFinishing();
    }






    private void reloadProperties() {
        mProperties.loadTermuxPropertiesFromDisk();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onReloadProperties();
    }



    private void setActivityTheme() {
        // Update NightMode.APP_NIGHT_MODE
        TermuxThemeUtils.setAppNightMode(mProperties.getNightMode());

        // Set activity night mode. If NightMode.SYSTEM is set, then android will automatically
        // trigger recreation of activity when uiMode/dark mode configuration is changed so that
        // day or night theme takes affect.
        AppCompatActivityUtils.setNightMode(this, NightMode.getAppNightMode().getName(), true);
    }

    private void setMargins() {
        // Applied to the terminal body itself so the chrome stays full-bleed.
        View terminalBody = findViewById(R.id.terminal_body);
        if (terminalBody == null) return;
        int marginHorizontal = Math.max(mProperties.getTerminalMarginHorizontal(), 10);
        int marginVertical = 0;
        ViewUtils.setLayoutMarginsInDp(terminalBody, marginHorizontal, marginVertical, marginHorizontal, marginVertical);
    }



    public void addTermuxActivityRootViewGlobalLayoutListener() {
        getTermuxActivityRootView().getViewTreeObserver().addOnGlobalLayoutListener(getTermuxActivityRootView());
    }

    public void removeTermuxActivityRootViewGlobalLayoutListener() {
        if (getTermuxActivityRootView() != null)
            getTermuxActivityRootView().getViewTreeObserver().removeOnGlobalLayoutListener(getTermuxActivityRootView());
    }



    private void setTermuxTerminalViewAndClients() {
        // Set termux terminal view and session clients
        mTermuxTerminalSessionActivityClient = new TermuxTerminalSessionActivityClient(this);
        mTermuxTerminalViewClient = new TermuxTerminalViewClient(this, mTermuxTerminalSessionActivityClient);

        // Set termux terminal view
        mTerminalView = findViewById(R.id.terminal_view);
        mTerminalView.setContentInset((int) ViewUtils.dpToPx(this, 6));
        mTerminalView.setTerminalViewClient(mTermuxTerminalViewClient);

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onCreate();

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onCreate();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setCompanionWebView() {
        mWebView = findViewById(R.id.oyster_web_view);
        mWebProgress = findViewById(R.id.oyster_web_progress);
        WebSettings settings = mWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP)
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            settings.setSafeBrowsingEnabled(true);

        mWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (mLoadedWebSession != null && title != null && !title.trim().isEmpty())
                    getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
                        .putString("companion_title_" + mLoadedWebSession, title.trim()).apply();
                refreshSessionTabs();
                persistSessions();
            }

            @Override
            public void onProgressChanged(WebView view, int progress) {
                if (mWebProgress == null) return;
                mWebProgress.setProgressCompat(progress, true);
                mWebProgress.setVisibility(progress < 100 && view.getVisibility() == View.VISIBLE ?
                    View.VISIBLE : View.GONE);
            }
        });
        mWebView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleCompanionNavigation(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleCompanionNavigation(Uri.parse(url));
            }

            @Override
            public void onReceivedHttpAuthRequest(WebView view, HttpAuthHandler handler,
                                                  String host, String realm) {
                CompanionTarget target = mLoadedWebSession == null ? null : mCompanionTargets.get(mLoadedWebSession);
                com.termux.app.ui.OysterDialogs.httpAuth(TermuxActivity.this,
                    target != null && target.manual ? "" : "opencode",
                    handler::proceed, () -> {
                        handler.cancel();
                        showTerminalMode(true);
                    });
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (mWebProgress != null) mWebProgress.setVisibility(View.GONE);
                rememberCurrentWebPage();
                persistSessions();
            }
        });
    }

    private boolean handleCompanionNavigation(Uri uri) {
        CompanionTarget target = mLoadedWebSession == null ? null : mCompanionTargets.get(mLoadedWebSession);
        if (target != null && sameOrigin(uri.toString(), target.localUrl)) return false;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException ignored) {}
        return true;
    }

    private void rememberCurrentWebPage() {
        if (mWebView == null || mLoadedWebSession == null) return;
        String url = mWebView.getUrl();
        CompanionTarget target = mCompanionTargets.get(mLoadedWebSession);
        if (url != null && target != null && sameOrigin(url, target.localUrl))
            getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
                .putString("companion_page_" + mLoadedWebSession, url).apply();
    }

    public void toggleCompanionView() {
        if (mWebView == null) return;
        if (mWebView.getVisibility() == View.VISIBLE) {
            showTerminalMode(true);
            return;
        }
        TerminalSession session = getCurrentSession();
        CompanionTarget target = session == null ? null : mCompanionTargets.get(session.mHandle);
        if (session != null && target != null && target.localUrl != null)
            showWebMode(session, target, true);
    }

    private void showTerminalMode(boolean remember) {
        if (mSessionPicker != null) mSessionPicker.dismiss();
        if (rememberCurrentWebMode(remember, false) && mWebView != null) rememberCurrentWebPage();
        if (mWebView != null) mWebView.setVisibility(View.GONE);
        if (mWebProgress != null) mWebProgress.setVisibility(View.GONE);
        if (mTerminalView != null) {
            mTerminalView.setVisibility(View.VISIBLE);
            mTerminalView.requestFocus();
        }
        syncCompanionChrome();
    }

    private void showWebMode(TerminalSession session, CompanionTarget target, boolean remember) {
        if (target.localUrl == null || mWebView == null) return;
        if (mSessionPicker != null) mSessionPicker.dismiss();
        rememberCurrentWebPage();
        String previousSession = mLoadedWebSession;
        mLoadedWebSession = session.mHandle;
        if (remember) getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .putBoolean("companion_mode_" + session.mHandle, true).apply();
        mTerminalView.setVisibility(View.GONE);
        mWebView.setVisibility(View.VISIBLE);
        String page = getSharedPreferences("oyster_ui", MODE_PRIVATE)
            .getString("companion_page_" + session.mHandle, target.localUrl);
        if (!sameOrigin(page, target.localUrl)) page = target.remote ? rebasePage(page, target.localUrl) : target.localUrl;
        if (!page.equals(mWebView.getUrl()) || !session.mHandle.equals(previousSession))
            mWebView.loadUrl(page);
        else if (mWebView.getUrl() == null) mWebView.loadUrl(page);
        mWebView.requestFocus();
        syncCompanionChrome();
    }

    private boolean rememberCurrentWebMode(boolean remember, boolean selected) {
        TerminalSession session = getCurrentSession();
        if (!remember || session == null) return false;
        getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .putBoolean("companion_mode_" + session.mHandle, selected).apply();
        persistSessions();
        return true;
    }

    private void syncCompanionChrome() {
        refreshSessionTabs();
        if (mExtraKeysView == null) return;
        TerminalSession session = getCurrentSession();
        CompanionTarget target = session == null ? null : mCompanionTargets.get(session.mHandle);
        boolean available = target != null && target.localUrl != null;
        boolean selected = available && mWebView != null &&
            mWebView.getVisibility() == View.VISIBLE && session.mHandle.equals(mLoadedWebSession);
        String label = available ? companionTitle(session, target) : null;
        ArrayList<OysterWebOption> portals = new ArrayList<>();
        if (session != null) {
            List<OysterWebOption> detected = mPortalSuggestions.get(session.mHandle);
            if (detected != null) for (OysterWebOption option : detected) {
                Uri uri = Uri.parse(option.getUrl());
                if (target != null && ((!target.remote && sameOrigin(option.getUrl(), target.localUrl)) ||
                    (target.remote && uri.getPort() == target.remotePort))) continue;
                portals.add(option);
            }
        }
        for (String url : getRecentUrls()) {
            boolean duplicate = false;
            for (OysterWebOption option : portals)
                if (option.getUrl().equals(url)) { duplicate = true; break; }
            if (!duplicate) portals.add(new OysterWebOption(portalLabel(url), url));
        }
        mExtraKeysView.setWebState(available, selected, label, portals);
    }

    private String companionTitle(TerminalSession session, CompanionTarget target) {
        String title = getSharedPreferences("oyster_ui", MODE_PRIVATE)
            .getString("companion_title_" + session.mHandle, null);
        if (title == null || title.trim().isEmpty())
            title = target.manual ? Uri.parse(target.remote ? target.scheme + "://" +
                target.remoteHost : target.endpoint).getHost() : "OpenCode";
        return title == null || title.trim().isEmpty() ? getString(R.string.oyster_web) : title.trim();
    }

    public void onCurrentSessionChanged(@Nullable TerminalSession session) {
        if (mSessionPicker != null) mSessionPicker.dismiss();
        rememberCurrentWebPage();
        if (mWebView != null) mWebView.setVisibility(View.GONE);
        if (mWebProgress != null) mWebProgress.setVisibility(View.GONE);
        if (mTerminalView != null) mTerminalView.setVisibility(View.VISIBLE);
        mHerdrTargetHandle = session == null ? null : session.mHandle;
        stopHerdrEvents();
        if (mHerdrBar != null) mHerdrBar.hide();
        syncCompanionChrome();
        if (session == null) return;

        scheduleHerdrDetection(session, true);

        CompanionTarget target = mCompanionTargets.get(session.mHandle);
        if (target == null) {
            target = loadCompanionTarget(session.mHandle);
            if (target != null) mCompanionTargets.put(session.mHandle, target);
        }
        if (target != null && target.manual && !target.remote) {
            boolean selected = getSharedPreferences("oyster_ui", MODE_PRIVATE)
                .getBoolean("companion_mode_" + session.mHandle, false);
            if (selected) showWebMode(session, target, false);
            else syncCompanionChrome();
            return;
        }
        scheduleCompanionDetection(session, true);
    }

    public void onTerminalTextChanged(@NonNull TerminalSession session) {
        if (session != getCurrentSession()) return;
        scheduleHerdrDetection(session, false);
        scheduleCompanionDetection(session, false);
    }

    private void scheduleCompanionDetection(TerminalSession session, boolean immediate) {
        if (mPendingCompanionDetection != null)
            mCompanionHandler.removeCallbacks(mPendingCompanionDetection);
        mPendingCompanionDetection = () -> detectCompanion(session, immediate);
        mCompanionHandler.postDelayed(mPendingCompanionDetection, immediate ? 0 : 750);
    }

    private void scheduleHerdrDetection(TerminalSession session, boolean immediate) {
        if (mPendingHerdrDetection != null)
            mCompanionHandler.removeCallbacks(mPendingHerdrDetection);
        mPendingHerdrDetection = () -> detectHerdr(session, immediate);
        mCompanionHandler.postDelayed(mPendingHerdrDetection, immediate ? 0 : 500);
    }

    private void detectHerdr(TerminalSession session, boolean force) {
        if (!mIsVisible || session != getCurrentSession() || mTermuxService == null) return;
        long now = android.os.SystemClock.elapsedRealtime();
        Long last = mLastHerdrDiscovery.get(session.mHandle);
        // While the event stream is alive, focus and status arrive as deltas; snapshots are
        // only a slow safety net instead of a 2.5 s poll (which spams SSH while the TUI redraws).
        long throttle = isHerdrStreaming(session.mHandle) ? 15000 : 2500;
        if (!force && last != null && now - last < throttle) {
            mPendingHerdrDetection = () -> detectHerdr(session, false);
            mCompanionHandler.postDelayed(mPendingHerdrDetection, throttle - (now - last));
            return;
        }
        mLastHerdrDiscovery.put(session.mHandle, now);

        TermuxSession termuxSession = mTermuxService.getTermuxSessionForTerminalSession(session);
        boolean remote = termuxSession != null &&
            (TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh")
                .equals(termuxSession.getExecutionCommand().executable);
        SshProfileStore store = remote ? new SshProfileStore(this) : null;
        SshProfile profile = remote ? getSshProfile(session) : null;
        if (remote && profile == null) {
            hideHerdr(session.mHandle);
            return;
        }
        mCompanionExecutor.execute(() -> loadHerdrState(session.mHandle, store, profile));
    }

    private void focusHerdr(String area, String id) {
        TerminalSession session = getCurrentSession();
        if (session == null || mTermuxService == null) return;
        TermuxSession termuxSession = mTermuxService.getTermuxSessionForTerminalSession(session);
        boolean remote = termuxSession != null &&
            (TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh")
                .equals(termuxSession.getExecutionCommand().executable);
        SshProfileStore store = remote ? new SshProfileStore(this) : null;
        SshProfile profile = remote ? getSshProfile(session) : null;
        if (remote && profile == null) return;
        mCompanionExecutor.execute(() -> {
            if (runHerdrCommand(store, profile, area, "focus", id) != null) {
                loadHerdrState(session.mHandle, store, profile);
                mCompanionHandler.post(() -> enterHerdrIfAtPrompt(session.mHandle));
            }
        });
    }

    /**
     * Show the focused Herdr tab in the same terminal body. When the user is already
     * inside Herdr (alternate screen active) the background focus above already moved
     * their view, so there is nothing to type. Otherwise attach by running {@code herdr}
     * in the current shell, exactly as if the user had typed it.
     */
    private void enterHerdrIfAtPrompt(String handle) {
        TerminalSession current = getCurrentSession();
        if (current == null || !handle.equals(current.mHandle) || !current.isRunning()) return;
        if (current.getEmulator().isAlternateBufferActive()) return;
        // Paste the text and submit with a real Enter keypress: a trailing newline inside the
        // paste would stay literal when the shell uses bracketed paste (e.g. fish), so Enter
        // must be sent outside the paste markers.
        current.getEmulator().paste("herdr");
        current.writeCodePoint(false, '\r');
    }

    private void loadHerdrState(String handle, @Nullable SshProfileStore store,
                                @Nullable SshProfile profile) {
        String output = runHerdrCommand(store, profile, "api", "snapshot");
        if (output == null) {
            hideHerdr(handle);
            return;
        }
        try {
            JSONObject result = new JSONObject(output).optJSONObject("result");
            JSONObject snapshot = result == null ? null : result.optJSONObject("snapshot");
            if (snapshot == null) throw new IllegalArgumentException("Missing Herdr snapshot");
            String workspaceId = snapshot.optString("focused_workspace_id", "");
            String tabId = snapshot.optString("focused_tab_id", "");
            JSONArray workspaceJson = snapshot.optJSONArray("workspaces");
            JSONArray tabJson = snapshot.optJSONArray("tabs");
            JSONArray paneJson = snapshot.optJSONArray("panes");
            if (workspaceJson == null || tabJson == null || paneJson == null)
                throw new IllegalArgumentException("Missing Herdr tabs");

            ArrayList<OysterHerdrWorkspaceItem> workspaces = new ArrayList<>();
            for (int i = 0; i < workspaceJson.length(); i++) {
                JSONObject item = workspaceJson.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("workspace_id", "");
                if (id.isEmpty()) continue;
                String label = item.optString("label", "").trim();
                if (label.isEmpty()) label = Integer.toString(item.optInt("number", i + 1));
                workspaces.add(new OysterHerdrWorkspaceItem(id, label,
                    item.optString("agent_status", "unknown"), item.optString("active_tab_id", "")));
            }
            ArrayList<OysterHerdrTabItem> tabs = new ArrayList<>();
            for (int i = 0; i < tabJson.length(); i++) {
                JSONObject item = tabJson.optJSONObject(i);
                if (item == null) continue;
                String id = item.optString("tab_id", "");
                String owner = item.optString("workspace_id", "");
                if (id.isEmpty() || owner.isEmpty()) continue;
                String label = item.optString("label", "").trim();
                if (label.isEmpty()) label = Integer.toString(item.optInt("number", i + 1));
                tabs.add(new OysterHerdrTabItem(id, owner, label,
                    item.optString("agent_status", "unknown")));
            }
            ArrayList<String> paneIds = new ArrayList<>();
            Map<String, String> paneTabs = new HashMap<>();
            for (int i = 0; i < paneJson.length(); i++) {
                JSONObject item = paneJson.optJSONObject(i);
                if (item != null && !item.optString("pane_id", "").isEmpty()) {
                    paneIds.add(item.optString("pane_id"));
                    String tab = item.optString("tab_id", "");
                    if (!tab.isEmpty()) paneTabs.put(item.optString("pane_id"), tab);
                }
            }
            if (workspaces.isEmpty()) throw new IllegalArgumentException("Empty Herdr session");
            synchronized (this) {
                mHerdrPaneTabs.clear();
                mHerdrPaneTabs.putAll(paneTabs);
            }
            if (profile != null) startHerdrEvents(handle, store, profile, paneIds);
            mCompanionHandler.post(() -> {
                TerminalSession current = getCurrentSession();
                if (current != null && handle.equals(current.mHandle) && mHerdrBar != null) {
                    mHerdrBar.show(workspaces, tabs, workspaceId, tabId);
                }
            });
        } catch (Exception ignored) {
            hideHerdr(handle);
        }
    }

    private void hideHerdr(String handle) {
        mCompanionHandler.post(() -> {
            TerminalSession current = getCurrentSession();
            if (current != null && handle.equals(current.mHandle) && mHerdrBar != null) {
                mHerdrBar.hide();
            }
        });
    }

    private synchronized void startHerdrEvents(String handle, SshProfileStore store, SshProfile profile,
                                               List<String> paneIds) {
        if (!handle.equals(mHerdrTargetHandle)) return;
        String paneSignature = android.text.TextUtils.join("\n", paneIds);
        if (handle.equals(mHerdrEventHandle) && mHerdrEventProcess != null &&
            paneSignature.equals(mHerdrEventPanes) && !hasExited(mHerdrEventProcess)) return;
        stopHerdrEvents();

        String bridge = "import os,selectors,socket,sys\n" +
            "path=os.path.join(os.environ.get('XDG_CONFIG_HOME',os.path.expanduser('~/.config')),'herdr','herdr.sock')\n" +
            "sock=socket.socket(socket.AF_UNIX,socket.SOCK_STREAM)\n" +
            "sock.connect(path)\n" +
            "source=sys.stdin.buffer\n" +
            "sink=sys.stdout.buffer\n" +
            "selector=selectors.DefaultSelector()\n" +
            "selector.register(sock,selectors.EVENT_READ)\n" +
            "selector.register(source,selectors.EVENT_READ)\n" +
            "while True:\n" +
            " for key,_ in selector.select():\n" +
            "  data=sock.recv(65536) if key.fileobj is sock else source.read1(65536)\n" +
            "  if not data: raise SystemExit\n" +
            "  if key.fileobj is sock: sink.write(data); sink.flush()\n" +
            "  else: sock.sendall(data)\n";
        String remote = "if command -v python3 >/dev/null 2>&1; then exec python3 -u -c " +
            shellQuote(bridge) + "; elif command -v nc >/dev/null 2>&1; then " +
            "exec nc -U \"$HOME/.config/herdr/herdr.sock\"; fi; exit 127";
        ArrayList<String> command = buildSshCommand(store, profile);
        if (command == null) return;
        command.add(remote);
        try {
            Process process = termuxProcessBuilder(command).redirectErrorStream(true).start();
            JSONArray subscriptions = new JSONArray();
            String[] eventTypes = {"workspace.created", "workspace.updated", "workspace.renamed",
                "workspace.closed", "workspace.focused", "tab.created", "tab.closed", "tab.focused",
                "tab.renamed", "tab.moved", "pane.exited", "pane.agent_detected",
                "pane.created", "pane.closed"};
            for (String type : eventTypes) subscriptions.put(new JSONObject().put("type", type));
            for (String paneId : paneIds) subscriptions.put(new JSONObject()
                .put("type", "pane.agent_status_changed").put("pane_id", paneId));
            JSONObject request = new JSONObject().put("id", "oyster-events")
                .put("method", "events.subscribe")
                .put("params", new JSONObject().put("subscriptions", subscriptions));
            process.getOutputStream().write((request.toString() + "\n")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            process.getOutputStream().flush();
            mHerdrEventProcess = process;
            mHerdrEventHandle = handle;
            mHerdrEventPanes = paneSignature;
            new Thread(() -> readHerdrEvents(handle, process), "Oyster Herdr events").start();
        } catch (Exception ignored) {}
    }

    private void readHerdrEvents(String handle, Process process) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            boolean subscribed = false;
            while ((line = reader.readLine()) != null) {
                if (!subscribed) {
                    if (line.contains("\"id\":\"oyster-events\"") && line.contains("\"result\""))
                        subscribed = true;
                    else Logger.logWarn(LOG_TAG, "Herdr event bridge: " + line);
                    continue;
                }
                handleHerdrEvent(handle, line);
            }
        } catch (Exception ignored) {
        } finally {
            if (!hasExited(process)) process.destroy();
            synchronized (this) {
                if (mHerdrEventProcess == process) {
                    mHerdrEventProcess = null;
                    mHerdrEventHandle = null;
                    mHerdrEventPanes = null;
                }
            }
        }
    }

    /**
     * Apply one event line directly: focus and agent-status deltas update the bar instantly
     * with no process to spawn, so the bar tracks rapid focus flips instead of lagging one
     * SSH snapshot behind. Only structural changes (create/close/rename/move) fall back to
     * a debounced snapshot; routine pane output noise is ignored on purpose.
     */
    private void handleHerdrEvent(String handle, String line) {
        try {
            JSONObject envelope = new JSONObject(line);
            JSONObject data = envelope.optJSONObject("data");
            if (data == null) data = envelope;
            String kind = envelope.optString("event", "");
            if (kind.isEmpty()) kind = data.optString("type", "");
            kind = kind.replace('.', '_');
            switch (kind) {
                case "workspace_focused": {
                    String workspaceId = data.optString("workspace_id", "");
                    if (!workspaceId.isEmpty()) postHerdrFocus(handle, workspaceId, "");
                    return;
                }
                case "tab_focused": {
                    String workspaceId = data.optString("workspace_id", "");
                    String tabId = data.optString("tab_id", "");
                    if (!tabId.isEmpty()) postHerdrFocus(handle, workspaceId, tabId);
                    return;
                }
                case "pane_agent_status_changed": {
                    String paneId = data.optString("pane_id", "");
                    String status = data.optString("agent_status", "");
                    String tabId;
                    synchronized (this) {
                        tabId = mHerdrPaneTabs.get(paneId);
                    }
                    if (!paneId.isEmpty() && !status.isEmpty() && tabId != null)
                        postHerdrPaneStatus(handle, tabId, status);
                    return;
                }
                default: {
                    if (kind.contains("created") || kind.contains("closed")
                        || kind.contains("renamed") || kind.contains("moved"))
                        scheduleHerdrEventRefresh(handle);
                    return;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void postHerdrFocus(String handle, String workspaceId, String tabId) {
        mCompanionHandler.post(() -> {
            // Focus storms (agents driving Herdr flip tabs many times a second) converge here:
            // keep only the latest and render it once per beat instead of flickering.
            mPendingHerdrFocusHandle = handle;
            mPendingHerdrFocusWs = workspaceId;
            mPendingHerdrFocusTab = tabId;
            if (mPendingHerdrFocusApply != null) return;
            mPendingHerdrFocusApply = () -> {
                mPendingHerdrFocusApply = null;
                TerminalSession focused = getCurrentSession();
                if (focused == null || !mPendingHerdrFocusHandle.equals(focused.mHandle)
                    || mHerdrBar == null) return;
                if (!mHerdrBar.updateFocus(mPendingHerdrFocusWs, mPendingHerdrFocusTab))
                    scheduleHerdrEventRefresh(mPendingHerdrFocusHandle);
            };
            mCompanionHandler.postDelayed(mPendingHerdrFocusApply, 300);
        });
    }

    private void postHerdrPaneStatus(String handle, String tabId, String status) {
        mCompanionHandler.post(() -> {
            TerminalSession current = getCurrentSession();
            if (current == null || !handle.equals(current.mHandle) || mHerdrBar == null) return;
            if (!mHerdrBar.updateTabStatus(tabId, status)) scheduleHerdrEventRefresh(handle);
        });
    }

    private synchronized boolean isHerdrStreaming(String handle) {
        return mHerdrEventProcess != null && handle.equals(mHerdrEventHandle)
            && !hasExited(mHerdrEventProcess);
    }

    private void scheduleHerdrEventRefresh(String handle) {
        mCompanionHandler.post(() -> {
            if (mPendingHerdrEventRefresh != null)
                mCompanionHandler.removeCallbacks(mPendingHerdrEventRefresh);
            mPendingHerdrEventRefresh = () -> {
                TerminalSession current = getCurrentSession();
                if (current != null && handle.equals(current.mHandle)) detectHerdr(current, true);
            };
            mCompanionHandler.postDelayed(mPendingHerdrEventRefresh, 200);
        });
    }

    private synchronized void stopHerdrEvents() {
        Process process = mHerdrEventProcess;
        mHerdrEventProcess = null;
        mHerdrEventHandle = null;
        mHerdrEventPanes = null;
        mHerdrPaneTabs.clear();
        if (process != null) process.destroy();
    }

    private void detectCompanion(TerminalSession session, boolean force) {
        if (session != getCurrentSession() || mTermuxService == null) return;
        long now = android.os.SystemClock.elapsedRealtime();
        Long last = mLastCompanionDiscovery.get(session.mHandle);
        if (!force && last != null && now - last < 5000) {
            mPendingCompanionDetection = () -> detectCompanion(session, false);
            mCompanionHandler.postDelayed(mPendingCompanionDetection, 5000 - (now - last));
            return;
        }
        mLastCompanionDiscovery.put(session.mHandle, now);

        ArrayList<String> transcriptUrls = new ArrayList<>();
        String transcript = ShellUtils.getTerminalSessionTranscriptText(session, true, true);
        if (transcript != null) {
            LinkedHashSet<CharSequence> extracted = TermuxUrlUtils.extractUrls(transcript);
            ArrayList<CharSequence> latestFirst = new ArrayList<>(extracted);
            Collections.reverse(latestFirst);
            for (CharSequence url : latestFirst) transcriptUrls.add(url.toString());
        }

        String tailscaleLogin = findTailscaleLogin(transcript, transcriptUrls);
        if (tailscaleLogin != null) {
            showTailscaleLogin(session, tailscaleLogin);
            transcriptUrls.removeIf(url -> url.startsWith(TAILSCALE_LOGIN_PREFIX));
        }

        CompanionTarget saved = mCompanionTargets.get(session.mHandle);
        SshProfile profile = getSshProfile(session);
        if (profile == null) {
            mCompanionExecutor.execute(() -> detectLocalCompanion(session.mHandle, saved, transcriptUrls));
        } else {
            SshProfileStore store = new SshProfileStore(this);
            SshProfileStore.SshIdentity identity = store.getIdentity(profile.getIdentityId());
            if (identity != null && SshProfileStore.AUTH_PRIVATE_KEY.equals(identity.getAuthType()))
                mCompanionExecutor.execute(() -> detectRemoteCompanion(session.mHandle, store, profile,
                    saved, transcriptUrls));
        }
    }

    @Nullable
    private static String findTailscaleLogin(@Nullable String transcript, @NonNull List<String> urls) {
        for (String url : urls) {
            if (url.startsWith(TAILSCALE_LOGIN_PREFIX) && url.length() >= TAILSCALE_LOGIN_PREFIX.length() + 8)
                return url;
        }
        if (transcript == null || !transcript.contains("Tailscale SSH requires an additional check")) return null;
        Matcher matcher = WRAPPED_TAILSCALE_LOGIN.matcher(transcript);
        return matcher.find() ? matcher.group().replace("\r", "").replace("\n", "") : null;
    }

    private void showTailscaleLogin(@NonNull TerminalSession session, @NonNull String url) {
        if (url.equals(mLastTailscaleCheck.put(session.mHandle, url))) return;
        Snackbar.make(mTerminalView, R.string.oyster_tailscale_check, Snackbar.LENGTH_INDEFINITE)
            .setAction(R.string.oyster_tailscale_sign_in, view -> ShareUtils.openUrl(this, url))
            .show();
    }

    private void detectLocalCompanion(String handle, CompanionTarget saved, List<String> transcriptUrls) {
        LinkedHashMap<String, String> portals = new LinkedHashMap<>();
        if (saved != null && saved.manual) {
            if (!saved.remote && saved.endpoint != null)
                portals.put(saved.endpoint, portalLabel(saved.endpoint));
            publishPortalSuggestions(handle, portals);
            publishCompanion(handle, saved);
            return;
        }
        CompanionTarget detected = null;
        if (saved != null && !saved.remote && probeOpenCode(saved.endpoint, false)) {
            saved.localUrl = saved.endpoint;
            portals.put(saved.endpoint, portalLabel(saved.endpoint));
            detected = saved;
        }
        for (String candidate : transcriptUrls) {
            String endpoint = normalizeHttpOrigin(candidate);
            if (endpoint == null || !isLoopback(endpoint)) continue;
            boolean openCode = probeOpenCode(endpoint, true);
            if (openCode || probeWeb(endpoint)) portals.put(endpoint, portalLabel(endpoint));
            if (openCode && detected == null) detected = CompanionTarget.local(endpoint);
        }
        ArrayList<Integer> ports = new ArrayList<>(getLocalListeningPorts());
        Collections.sort(ports);
        for (int port : ports) {
            String endpoint = "http://127.0.0.1:" + port;
            boolean openCode = probeOpenCode(endpoint, true);
            if (openCode || probeWeb(endpoint)) portals.put(endpoint, portalLabel(endpoint));
            if (openCode && detected == null) detected = CompanionTarget.local(endpoint);
        }
        publishPortalSuggestions(handle, portals);
        if (detected != null) publishCompanion(handle, detected);
        else clearCompanionIfCurrent(handle);
    }

    private void detectRemoteCompanion(String handle, SshProfileStore store, SshProfile profile,
                                       CompanionTarget saved, List<String> transcriptUrls) {
        Process existingTunnel = mCompanionTunnels.get(handle);
        if (saved != null && saved.manual) {
            if (saved.localUrl != null && existingTunnel != null && !hasExited(existingTunnel) &&
                probeWeb(saved.localUrl)) publishCompanion(handle, saved);
            else connectRemoteCompanion(handle, store, profile, saved);
            return;
        }
        boolean connected = false;
        if (saved != null && saved.remote && saved.localUrl != null && existingTunnel != null &&
            !hasExited(existingTunnel) && probeOpenCode(saved.localUrl, true)) {
            publishCompanion(handle, saved);
            connected = true;
        }
        if (!connected && saved != null && saved.remote)
            connected = connectRemoteCompanion(handle, store, profile, saved);
        if (!connected) {
            for (String candidate : transcriptUrls) {
                Uri uri = Uri.parse(candidate);
                if (!"http".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null ||
                    !isLoopback(candidate)) continue;
                int port = uri.getPort() == -1 ? 80 : uri.getPort();
                connected = connectRemoteCompanion(handle, store, profile,
                    CompanionTarget.remote(uri.getHost(), port));
                if (!connected)
                    connected = connectRemoteCompanion(handle, store, profile,
                        CompanionTarget.manualRemote(uri));
                if (connected) break;
            }
        }

        String output = runSshCommand(store, profile, "ss -ltnpH 2>/dev/null");
        LinkedHashMap<Integer, String> listeningPorts = new LinkedHashMap<>();
        if (output != null) {
            for (String line : output.split("\\n")) {
                String[] fields = line.trim().split("\\s+");
                if (fields.length < 4) continue;
                String address = fields[3];
                int colon = address.lastIndexOf(':');
                if (colon < 0) continue;
                try {
                    int port = Integer.parseInt(address.substring(colon + 1));
                    if (port > 0 && listeningPorts.size() < 16)
                        listeningPorts.put(port, listenerLabel(line, port));
                    if (!connected && line.toLowerCase(java.util.Locale.ROOT).contains("opencode")) {
                        String host = address.substring(0, colon).replace("[", "").replace("]", "");
                        if (host.isEmpty() || "*".equals(host) || "0.0.0.0".equals(host) || "::".equals(host))
                            host = "127.0.0.1";
                        connected = connectRemoteCompanion(handle, store, profile,
                            CompanionTarget.remote(host, port));
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        LinkedHashMap<String, String> portals = new LinkedHashMap<>();
        if (!listeningPorts.isEmpty()) {
            StringBuilder command = new StringBuilder("for p in");
            for (int port : listeningPorts.keySet()) command.append(' ').append(port);
            command.append("; do (c=$(curl -sS -o /dev/null --connect-timeout 0.4 --max-time 1 " +
                "-w '%{http_code}' http://127.0.0.1:$p/ 2>/dev/null); " +
                "[ -n \"$c\" ] && [ \"$c\" != 000 ] && echo $p) & done; wait");
            String webPorts = runSshCommand(store, profile, command.toString());
            if (webPorts != null) for (String value : webPorts.split("\\s+")) try {
                int port = Integer.parseInt(value);
                if (listeningPorts.containsKey(port)) {
                    String url = "http://127.0.0.1:" + port;
                    portals.put(url, listeningPorts.get(port));
                }
            } catch (NumberFormatException ignored) {}
        }
        publishPortalSuggestions(handle, portals);
        if (!connected) clearCompanionIfCurrent(handle);
    }

    private boolean connectRemoteCompanion(String handle, SshProfileStore store, SshProfile profile,
                                            CompanionTarget target) {
        Process oldTunnel = mCompanionTunnels.remove(handle);
        if (oldTunnel != null) oldTunnel.destroy();
        int localPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            localPort = socket.getLocalPort();
        } catch (Exception e) {
            return false;
        }

        SshProfileStore.SshCommand base = store.buildCommand(profile);
        String[] baseArguments = base.getArguments();
        if (baseArguments.length == 0) return false;
        ArrayList<String> command = new ArrayList<>();
        command.add(base.getExecutable());
        command.addAll(Arrays.asList(baseArguments).subList(0, baseArguments.length - 1));
        command.addAll(Arrays.asList("-N", "-o", "BatchMode=yes", "-o", "ConnectTimeout=6",
            "-o", "ExitOnForwardFailure=yes", "-o", "ServerAliveInterval=15", "-o",
            "ServerAliveCountMax=2", "-L", "127.0.0.1:" + localPort + ":" +
                target.remoteHost + ":" + target.remotePort));
        command.add(baseArguments[baseArguments.length - 1]);
        try {
            ProcessBuilder builder = termuxProcessBuilder(command);
            Process tunnel = builder.redirectErrorStream(true)
                .redirectOutput(new File("/dev/null")).start();
            String endpoint = (target.manual ? target.scheme : "http") + "://127.0.0.1:" +
                localPort + (target.manual ? target.path : "");
            for (int i = 0; i < 30; i++) {
                if (target.manual ? probeWeb(endpoint) : probeOpenCode(endpoint, true)) {
                    target.localUrl = endpoint;
                    mCompanionTunnels.put(handle, tunnel);
                    publishCompanion(handle, target);
                    return true;
                }
                if (hasExited(tunnel)) break;
                Thread.sleep(100);
            }
            tunnel.destroy();
        } catch (Exception ignored) {}
        return false;
    }

    @Nullable
    private String runSshCommand(SshProfileStore store, SshProfile profile, String remoteCommand) {
        ArrayList<String> command = buildSshCommand(store, profile);
        if (command == null) return null;
        command.add(remoteCommand);
        return runCommand(command);
    }

    @Nullable
    private static ArrayList<String> buildSshCommand(SshProfileStore store, SshProfile profile) {
        SshProfileStore.SshCommand base = store.buildCommand(profile);
        String[] baseArguments = base.getArguments();
        if (baseArguments.length == 0) return null;
        ArrayList<String> command = new ArrayList<>();
        command.add(base.getExecutable());
        command.addAll(Arrays.asList(baseArguments).subList(0, baseArguments.length - 1));
        command.addAll(Arrays.asList("-o", "BatchMode=yes", "-o", "ConnectTimeout=6"));
        command.add(baseArguments[baseArguments.length - 1]);
        return command;
    }

    @Nullable
    private String runHerdrCommand(@Nullable SshProfileStore store, @Nullable SshProfile profile,
                                   String... arguments) {
        if (profile == null) {
            ArrayList<String> command = new ArrayList<>();
            command.add(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/herdr");
            command.addAll(Arrays.asList(arguments));
            return runCommand(command);
        }
        if (store == null) return null;
        StringBuilder remote = new StringBuilder("h=$(command -v herdr 2>/dev/null); " +
            "[ -n \"$h\" ] || h=\"$HOME/.local/bin/herdr\"; " +
            "[ -x \"$h\" ] || exit 127; \"$h\"");
        for (String argument : arguments) remote.append(' ').append(shellQuote(argument));
        return runSshCommand(store, profile, remote.toString());
    }

    @Nullable
    private static String runCommand(List<String> command) {
        try {
            Process process = termuxProcessBuilder(command).redirectErrorStream(true).start();
            StringBuilder output = new StringBuilder();
            boolean overflow = false;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                char[] buffer = new char[8192];
                int read;
                while ((read = reader.read(buffer)) != -1) {
                    int remaining = 1048576 - output.length();
                    if (remaining > 0) output.append(buffer, 0, Math.min(read, remaining));
                    if (read > remaining) overflow = true;
                }
            }
            process.waitFor();
            return process.exitValue() == 0 && !overflow ? output.toString() : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private boolean probeOpenCode(String endpoint, boolean allowUnauthorized) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint + "/global/health").openConnection();
            connection.setConnectTimeout(700);
            connection.setReadTimeout(700);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "application/json");
            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_UNAUTHORIZED) return allowUnauthorized;
            if (status != HttpURLConnection.HTTP_OK) return false;
            InputStream input = connection.getInputStream();
            byte[] buffer = new byte[2048];
            int read = input.read(buffer);
            input.close();
            if (read <= 0) return false;
            String body = new String(buffer, 0, read, java.nio.charset.StandardCharsets.UTF_8);
            return body.contains("healthy") && body.contains("version");
        } catch (Exception ignored) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private boolean probeWeb(String endpoint) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setConnectTimeout(700);
            connection.setReadTimeout(700);
            connection.setInstanceFollowRedirects(false);
            int status = connection.getResponseCode();
            return status >= 100 && status < 500;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private Set<Integer> getLocalListeningPorts() {
        Set<Integer> ports = new HashSet<>();
        readLocalListeningPorts(new File("/proc/net/tcp"), ports);
        readLocalListeningPorts(new File("/proc/net/tcp6"), ports);
        return ports;
    }

    private void readLocalListeningPorts(File file, Set<Integer> ports) {
        try (BufferedReader reader = new BufferedReader(new java.io.FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] fields = line.trim().split("\\s+");
                if (fields.length < 8 || !"0A".equals(fields[3])) continue;
                if (Integer.parseInt(fields[7]) != android.os.Process.myUid()) continue;
                String local = fields[1];
                int colon = local.indexOf(':');
                if (colon >= 0) ports.add(Integer.parseInt(local.substring(colon + 1), 16));
            }
        } catch (Exception ignored) {}
    }

    private void publishCompanion(String handle, CompanionTarget target) {
        mCompanionTargets.put(handle, target);
        saveCompanionTarget(handle, target);
        mCompanionHandler.post(() -> {
            persistSessions();
            TerminalSession current = getCurrentSession();
            if (current == null || !handle.equals(current.mHandle)) return;
            boolean selected = getSharedPreferences("oyster_ui", MODE_PRIVATE)
                .getBoolean("companion_mode_" + handle, false);
            if (selected) showWebMode(current, target, false);
            else syncCompanionChrome();
        });
    }

    private void publishPortalSuggestions(String handle, Map<String, String> portals) {
        ArrayList<OysterWebOption> suggestions = new ArrayList<>();
        for (Map.Entry<String, String> portal : portals.entrySet())
            suggestions.add(new OysterWebOption(portal.getValue(), portal.getKey()));
        mCompanionHandler.post(() -> {
            if (suggestions.isEmpty()) mPortalSuggestions.remove(handle);
            else mPortalSuggestions.put(handle, suggestions);
            TerminalSession current = getCurrentSession();
            if (current != null && handle.equals(current.mHandle)) syncCompanionChrome();
        });
    }

    private static String listenerLabel(String line, int port) {
        String marker = "users:((\"";
        int start = line.indexOf(marker);
        if (start >= 0) {
            start += marker.length();
            int end = line.indexOf('"', start);
            if (end > start) return line.substring(start, end) + " • " + port;
        }
        return "Port " + port;
    }

    private static String portalLabel(String url) {
        Uri uri = Uri.parse(url);
        String host = uri.getHost();
        if (host == null) return url;
        return uri.getPort() == -1 ? host : host + ":" + uri.getPort();
    }

    private void clearCompanionIfCurrent(String handle) {
        mCompanionTargets.remove(handle);
        Process tunnel = mCompanionTunnels.remove(handle);
        if (tunnel != null) tunnel.destroy();
        getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .remove("companion_target_" + handle).remove("companion_page_" + handle)
            .remove("companion_title_" + handle).remove("companion_mode_" + handle).apply();
        mCompanionHandler.post(() -> {
            TerminalSession current = getCurrentSession();
            if (current != null && handle.equals(current.mHandle)) {
                if (mWebView != null) mWebView.setVisibility(View.GONE);
                if (mTerminalView != null) mTerminalView.setVisibility(View.VISIBLE);
                syncCompanionChrome();
                persistSessions();
            }
        });
    }

    private static ProcessBuilder termuxProcessBuilder(List<String> command) {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().put("HOME", TermuxConstants.TERMUX_HOME_DIR_PATH);
        builder.environment().put("PREFIX", TermuxConstants.TERMUX_PREFIX_DIR_PATH);
        builder.environment().put("PATH", TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + ":/system/bin");
        return builder;
    }

    @Nullable
    private SshProfile getSshProfile(TerminalSession session) {
        if (mTermuxService == null) return null;
        TermuxSession termuxSession = mTermuxService.getTermuxSessionForTerminalSession(session);
        if (termuxSession == null || !(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh")
            .equals(termuxSession.getExecutionCommand().executable)) return null;
        SshProfileStore store = new SshProfileStore(this);
        return findSshProfile(store, new ArrayList<>(store.listProfiles()),
            termuxSession.getExecutionCommand().arguments);
    }

    private void saveCompanionTarget(String handle, CompanionTarget target) {
        try {
            getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
                .putString("companion_target_" + handle, companionJson(target).toString()).apply();
        } catch (Exception ignored) {}
    }

    @Nullable
    private CompanionTarget loadCompanionTarget(String handle) {
        try {
            String saved = getSharedPreferences("oyster_ui", MODE_PRIVATE)
                .getString("companion_target_" + handle, null);
            return saved == null ? null : companionFromJson(new JSONObject(saved));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static JSONObject companionJson(CompanionTarget target) throws Exception {
        JSONObject json = new JSONObject();
        json.put("remote", target.remote);
        json.put("manual", target.manual);
        if (target.remote) {
            json.put("host", target.remoteHost);
            json.put("port", target.remotePort);
            json.put("scheme", target.scheme);
            json.put("path", target.path);
        } else json.put("endpoint", target.endpoint);
        return json;
    }

    private static CompanionTarget companionFromJson(JSONObject json) throws Exception {
        if (!json.optBoolean("remote"))
            return json.optBoolean("manual") ? CompanionTarget.manualLocal(json.getString("endpoint"))
                : CompanionTarget.local(json.getString("endpoint"));
        if (!json.optBoolean("manual"))
            return CompanionTarget.remote(json.getString("host"), json.getInt("port"));
        String scheme = json.optString("scheme", "http");
        String host = json.getString("host");
        int port = json.getInt("port");
        String path = json.optString("path", "/");
        String displayHost = host.contains(":") ? "[" + host + "]" : host;
        return CompanionTarget.manualRemote(Uri.parse(scheme + "://" + displayHost + ":" + port + path));
    }

    private void persistSessions() {
        if (mRestoringSessions || mTermuxService == null) return;
        JSONArray saved = new JSONArray();
        TerminalSession current = getCurrentSession();
        SshProfileStore profileStore = new SshProfileStore(this);
        ArrayList<SshProfile> profiles = new ArrayList<>(profileStore.listProfiles());
        for (int i = 0; i < mTermuxService.getTermuxSessionsSize(); i++) {
            TermuxSession termuxSession = mTermuxService.getTermuxSession(i);
            if (termuxSession == null) continue;
            TerminalSession session = termuxSession.getTerminalSession();
            boolean ssh = (TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh")
                .equals(termuxSession.getExecutionCommand().executable);
            SshProfile profile = ssh ? findSshProfile(profileStore, profiles,
                termuxSession.getExecutionCommand().arguments) : null;
            if (ssh && profile == null) continue;
            try {
                JSONObject item = new JSONObject();
                item.put("kind", ssh ? "ssh" : "local");
                if (profile != null) item.put("profileId", profile.getId());
                String directory = ssh ? mFileExplorer.getLastDirectory(session.mHandle) : session.getCwd();
                if (directory != null && !directory.isEmpty()) item.put("directory", directory);
                if (session.mSessionName != null && !session.mSessionName.trim().isEmpty())
                    item.put("label", session.mSessionName);
                item.put("selected", session == current);

                CompanionTarget target = mCompanionTargets.get(session.mHandle);
                if (target == null) target = loadCompanionTarget(session.mHandle);
                if (target != null) {
                    item.put("companion", companionJson(target));
                    item.put("web", getSharedPreferences("oyster_ui", MODE_PRIVATE)
                        .getBoolean("companion_mode_" + session.mHandle, false));
                    String page = getSharedPreferences("oyster_ui", MODE_PRIVATE)
                        .getString("companion_page_" + session.mHandle, null);
                    String title = getSharedPreferences("oyster_ui", MODE_PRIVATE)
                        .getString("companion_title_" + session.mHandle, null);
                    if (page != null) item.put("page", page);
                    if (title != null) item.put("title", title);
                }
                saved.put(item);
            } catch (Exception ignored) {}
        }
        getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .putString("persisted_sessions", saved.toString()).apply();
    }

    private boolean restoreSessions() {
        if (mTermuxService == null || !mTermuxService.isTermuxSessionsEmpty()) return false;
        JSONArray saved;
        try {
            saved = new JSONArray(getSharedPreferences("oyster_ui", MODE_PRIVATE)
                .getString("persisted_sessions", "[]"));
        } catch (Exception ignored) {
            return false;
        }
        if (saved.length() == 0) return false;

        mRestoringSessions = true;
        TerminalSession selected = null;
        int restored = 0;
        SshProfileStore profileStore = new SshProfileStore(this);
        try {
            for (int i = 0; i < saved.length(); i++) {
                JSONObject item = saved.optJSONObject(i);
                if (item == null) continue;
                String directory = item.optString("directory", null);
                TerminalSession session;
                if ("ssh".equals(item.optString("kind"))) {
                    SshProfile profile = profileStore.getProfile(item.optString("profileId", ""));
                    if (profile == null) continue;
                    session = directory == null ? mTermuxTerminalSessionActivityClient.addSshSession(profile)
                        : mTermuxTerminalSessionActivityClient.addSshSessionAt(profile, directory);
                } else {
                    session = directory == null ? mTermuxTerminalSessionActivityClient.addNewSession(false, null)
                        : mTermuxTerminalSessionActivityClient.addNewSessionAt(directory);
                }
                if (session == null) continue;
                restored++;
                String label = item.optString("label", null);
                if (label != null && !label.trim().isEmpty()) {
                    session.mSessionName = label;
                    TermuxSession restoredSession = mTermuxService.getTermuxSessionForTerminalSession(session);
                    if (restoredSession != null) restoredSession.getExecutionCommand().shellName = label;
                }
                JSONObject companion = item.optJSONObject("companion");
                if (companion != null) try {
                    CompanionTarget target = companionFromJson(companion);
                    mCompanionTargets.put(session.mHandle, target);
                    saveCompanionTarget(session.mHandle, target);
                    getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
                        .putBoolean("companion_mode_" + session.mHandle, item.optBoolean("web"))
                        .putString("companion_page_" + session.mHandle, item.optString("page", null))
                        .putString("companion_title_" + session.mHandle, item.optString("title", null))
                        .apply();
                } catch (Exception ignored) {}
                if (item.optBoolean("selected")) selected = session;
            }
        } finally {
            mRestoringSessions = false;
        }
        if (restored == 0) return false;
        if (selected == null) selected = getCurrentSession();
        if (selected != null) mTermuxTerminalSessionActivityClient.setCurrentSession(selected);
        persistSessions();
        return true;
    }

    @Nullable
    private static String normalizeHttpOrigin(String candidate) {
        try {
            Uri uri = Uri.parse(candidate);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if ((!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) || host == null)
                return null;
            int port = uri.getPort();
            String displayHost = host.contains(":") ? "[" + host + "]" : host;
            return scheme.toLowerCase(java.util.Locale.ROOT) + "://" + displayHost +
                (port == -1 ? "" : ":" + port);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static boolean sameOrigin(String first, String second) {
        String firstOrigin = normalizeHttpOrigin(first);
        String secondOrigin = normalizeHttpOrigin(second);
        return firstOrigin != null && firstOrigin.equals(secondOrigin);
    }

    private static String rebasePage(String previous, String endpoint) {
        try {
            Uri page = Uri.parse(previous);
            String origin = normalizeHttpOrigin(endpoint);
            if (origin == null || page.getHost() == null) return endpoint;
            String path = page.getEncodedPath();
            if (path == null || path.isEmpty()) path = "/";
            if (page.getEncodedQuery() != null) path += "?" + page.getEncodedQuery();
            if (page.getEncodedFragment() != null) path += "#" + page.getEncodedFragment();
            return origin + path;
        } catch (Exception ignored) {
            return endpoint;
        }
    }

    private static boolean isLoopback(String endpoint) {
        String host = Uri.parse(endpoint).getHost();
        return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host) || "::1".equals(host);
    }

    private static boolean hasExited(Process process) {
        try {
            process.exitValue();
            return true;
        } catch (IllegalThreadStateException ignored) {
            return false;
        }
    }

    private static final class CompanionTarget {
        final boolean remote;
        final boolean manual;
        final String endpoint;
        final String remoteHost;
        final int remotePort;
        final String scheme;
        final String path;
        String localUrl;

        private CompanionTarget(boolean remote, boolean manual, String endpoint, String remoteHost,
                                int remotePort, String scheme, String path) {
            this.remote = remote;
            this.manual = manual;
            this.endpoint = endpoint;
            this.remoteHost = remoteHost;
            this.remotePort = remotePort;
            this.scheme = scheme;
            this.path = path == null || path.isEmpty() ? "/" : path;
            this.localUrl = remote ? null : endpoint;
        }

        static CompanionTarget local(String endpoint) {
            return new CompanionTarget(false, false, endpoint, null, -1, null, null);
        }

        static CompanionTarget manualLocal(String endpoint) {
            return new CompanionTarget(false, true, endpoint, null, -1, null, null);
        }

        static CompanionTarget remote(String host, int port) {
            return new CompanionTarget(true, false, null, host, port, "http", "/");
        }

        static CompanionTarget manualRemote(Uri uri) {
            String path = uri.getEncodedPath();
            if (path == null || path.isEmpty()) path = "/";
            if (uri.getEncodedQuery() != null) path += "?" + uri.getEncodedQuery();
            if (uri.getEncodedFragment() != null) path += "#" + uri.getEncodedFragment();
            int port = uri.getPort() == -1 ? ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80) : uri.getPort();
            return new CompanionTarget(true, true, null, uri.getHost(), port,
                uri.getScheme().toLowerCase(java.util.Locale.ROOT), path);
        }
    }

    private void setTermuxSessionsListView() {
        refreshSessionTabs();
    }

    private void installBundledHerdrIfMissing() {
        File destination = new File(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH, "herdr");
        if (destination.exists() || !destination.getParentFile().isDirectory()) return;
        mCompanionExecutor.execute(() -> {
            if (destination.exists()) return;
            File temporary = new File(destination.getParentFile(), ".herdr-oyster.tmp");
            try (InputStream input = getResources().openRawResource(R.raw.herdr_arm64);
                 FileOutputStream output = new FileOutputStream(temporary)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
                output.getFD().sync();
                Os.chmod(temporary.getAbsolutePath(), 0700);
                if (!temporary.renameTo(destination)) throw new java.io.IOException("rename failed");
            } catch (Exception e) {
                temporary.delete();
                Logger.logError(LOG_TAG, "Failed to install bundled Herdr: " + e.getMessage());
            }
        });
    }

    /** Build the top Material tab strip from the same sessions used by the legacy drawer. */
    private void setSessionTabsView() {
        mSessionTabs = findViewById(R.id.terminal_top_bar);
        mHerdrBar = findViewById(R.id.oyster_herdr_bar);
        mSessionPicker = findViewById(R.id.oyster_session_picker);
        mSessionTabs.setOnSettingsClickListener(this::openSettings);
        mSessionTabs.setOnNewSessionListener(this::showNewSessionMenu);
        mSessionTabs.setOnSessionSelectedListener(index -> mTermuxTerminalSessionActivityClient.switchToSession(index));
        mSessionTabs.setOnSessionMoveLeftListener(index -> mTermuxTerminalSessionActivityClient.moveSession(index, -1));
        mSessionTabs.setOnSessionMoveRightListener(index -> mTermuxTerminalSessionActivityClient.moveSession(index, 1));
        mSessionTabs.setOnSessionCloseListener(index -> mTermuxTerminalSessionActivityClient.closeSession(index));
        mSessionTabs.setOnSessionRenameListener(index -> {
            if (mTermuxService == null) return;
            TermuxSession termuxSession = mTermuxService.getTermuxSession(index);
            if (termuxSession != null)
                mTermuxTerminalSessionActivityClient.renameSession(termuxSession.getTerminalSession());
        });
        mHerdrBar.setOnWorkspaceSelectedListener(id -> focusHerdr("workspace", id));
        mHerdrBar.setOnTabSelectedListener(id -> focusHerdr("tab", id));
        refreshSessionTabs();
    }

    private void setFileExplorerView() {
        mFileExplorer = findViewById(R.id.oyster_file_explorer);
        mFileExplorer.setOnInsertPathListener(path -> pasteIntoTerminal(shellQuote(path)));
        mFileExplorer.setOnOpenPathListener(path -> pasteIntoTerminal("nano -- " + shellQuote(path) + "\n"));
    }

    public void showFileExplorer() {
        if (mFileExplorer == null || mFileExplorer.getVisibility() == View.VISIBLE || mTermuxService == null) return;
        TerminalSession terminalSession = getCurrentSession();
        TermuxSession termuxSession = mTermuxService.getTermuxSessionForTerminalSession(terminalSession);
        if (termuxSession == null || terminalSession == null) return;

        String executable = termuxSession.getExecutionCommand().executable;
        String[] arguments = termuxSession.getExecutionCommand().arguments;
        if ((TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh").equals(executable) &&
            arguments != null && arguments.length > 1) {
            mFileExplorer.showRemote(terminalSession.mHandle, executable,
                Arrays.copyOfRange(arguments, 1, arguments.length));
        } else {
            mFileExplorer.showLocal(terminalSession.mHandle, terminalSession.getCwd());
        }
    }

    private void showNewSessionMenu() {
        if (mSessionPicker == null) return;
        ArrayList<RecentChoice> recent = new ArrayList<>();
        for (RecentFolder folder : getRecentFolders()) recent.add(RecentChoice.folder(folder));
        for (String url : getRecentUrls()) recent.add(RecentChoice.web(url));
        ArrayList<OysterRecentSession> items = new ArrayList<>();
        for (RecentChoice choice : recent)
            items.add(new OysterRecentSession(choice.title, choice.summary, choice.kind));

        rememberCurrentWebPage();
        if (mTerminalView != null) mTerminalView.setVisibility(View.GONE);
        if (mWebView != null) mWebView.setVisibility(View.GONE);
        if (mWebProgress != null) mWebProgress.setVisibility(View.GONE);
        KeyboardUtils.hideSoftKeyboard(this, mTerminalView);
        mSessionPicker.show(items,
            () -> {
                mSessionPicker.dismiss();
                mTermuxTerminalSessionActivityClient.addNewSession(false, null);
            },
            () -> {
                mSessionPicker.dismiss();
                showSshSessionMenu();
            },
            () -> {
                mSessionPicker.dismiss();
                showOpenUrlDialog();
            },
            index -> {
                if (index < 0 || index >= recent.size()) return;
                mSessionPicker.dismiss();
                openRecentChoice(recent.get(index));
            },
            index -> {
                if (index < 0 || index >= recent.size()) return;
                RecentChoice choice = recent.remove(index);
                if ("web".equals(choice.kind)) dismissRecentUrl(choice.value);
                else dismissRecentFolder(choice.folder);
            });
    }

    private void dismissNewSessionPicker() {
        if (mSessionPicker != null) mSessionPicker.dismiss();
        onCurrentSessionChanged(getCurrentSession());
    }

    private void openRecentChoice(RecentChoice choice) {
        if ("web".equals(choice.kind)) {
            openUrlSession(choice.value);
        } else if (choice.folder.profileId == null) {
            mTermuxTerminalSessionActivityClient.addNewSessionAt(choice.folder.path);
        } else {
            SshProfile profile = new SshProfileStore(this).getProfile(choice.folder.profileId);
            if (profile != null)
                mTermuxTerminalSessionActivityClient.addSshSessionAt(profile, choice.folder.path);
        }
    }

    private ArrayList<RecentFolder> getRecentFolders() {
        LinkedHashMap<String, RecentFolder> folders = new LinkedHashMap<>();
        Set<String> dismissed = getSharedPreferences("oyster_ui", MODE_PRIVATE)
            .getStringSet("dismissed_recent_folders", java.util.Collections.emptySet());
        SshProfileStore profileStore = new SshProfileStore(this);
        ArrayList<SshProfile> profiles = new ArrayList<>(profileStore.listProfiles());
        if (mTermuxService != null) for (int i = 0; i < mTermuxService.getTermuxSessionsSize(); i++) {
            TermuxSession termuxSession = mTermuxService.getTermuxSession(i);
            if (termuxSession == null) continue;
            boolean ssh = (TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh")
                .equals(termuxSession.getExecutionCommand().executable);
            if (ssh) {
                SshProfile profile = findSshProfile(profileStore, profiles,
                    termuxSession.getExecutionCommand().arguments);
                String path = mFileExplorer.getLastDirectory(termuxSession.getTerminalSession().mHandle);
                if (profile != null && path != null) {
                    RecentFolder folder = new RecentFolder(path, profile.getId(), profile.getDisplayName());
                    if (!dismissed.contains(folder.key())) folders.put(folder.key(), folder);
                }
            } else {
                String path = termuxSession.getTerminalSession().getCwd();
                if (path != null && new File(path).isDirectory()) {
                    RecentFolder folder = new RecentFolder(path, null, null);
                    if (!dismissed.contains(folder.key())) folders.put(folder.key(), folder);
                }
            }
        }
        try {
            JSONArray saved = new JSONArray(getSharedPreferences("oyster_ui", MODE_PRIVATE)
                .getString("recent_folders", "[]"));
            for (int i = 0; i < saved.length() && folders.size() < 8; i++) {
                JSONObject item = saved.optJSONObject(i);
                String path = item == null ? saved.optString(i, null) : item.optString("path", null);
                String profileId = item == null ? null : item.optString("profileId", null);
                SshProfile profile = profileId == null ? null : profileStore.getProfile(profileId);
                if (path == null || (profileId == null && !new File(path).isDirectory()) ||
                    (profileId != null && profile == null)) continue;
                RecentFolder folder = new RecentFolder(path, profileId,
                    profile == null ? null : profile.getDisplayName());
                if (!dismissed.contains(folder.key())) folders.put(folder.key(), folder);
            }
        } catch (Exception ignored) {}
        ArrayList<RecentFolder> recent = new ArrayList<>(folders.values());
        if (recent.size() > 8) recent.subList(8, recent.size()).clear();
        JSONArray json = new JSONArray();
        for (RecentFolder folder : recent) {
            JSONObject item = new JSONObject();
            try {
                item.put("path", folder.path);
                if (folder.profileId != null) item.put("profileId", folder.profileId);
                json.put(item);
            } catch (Exception ignored) {}
        }
        getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .putString("recent_folders", json.toString()).apply();
        return recent;
    }

    private void dismissRecentFolder(RecentFolder folder) {
        Set<String> dismissed = new HashSet<>(getSharedPreferences("oyster_ui", MODE_PRIVATE)
            .getStringSet("dismissed_recent_folders", java.util.Collections.emptySet()));
        dismissed.add(folder.key());
        getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .putStringSet("dismissed_recent_folders", dismissed).apply();
    }

    private void showOpenUrlDialog() {
        com.termux.app.ui.OysterDialogs.textInput(this, R.string.oyster_open_url, "https://",
            android.R.string.ok, this::openUrlSession, -1, null);
    }

    public void openWebPortal(@Nullable String url) {
        if (url == null) showOpenUrlDialog();
        else openUrlSession(url);
    }

    private void openUrlSession(String value) {
        String url = normalizeWebUrl(value);
        if (url == null) {
            showToast(getString(R.string.oyster_invalid_url), true);
            showOpenUrlDialog();
            return;
        }
        Uri uri = Uri.parse(url);
        TerminalSession current = getCurrentSession();
        SshProfile profile = current == null ? null : getSshProfile(current);
        boolean sshHosted = profile != null && isLoopback(url);
        TerminalSession session;
        CompanionTarget target;

        if (sshHosted) {
            if ("https".equalsIgnoreCase(uri.getScheme())) {
                showToast(getString(R.string.oyster_ssh_https_portal), true);
                return;
            }
            SshProfileStore store = new SshProfileStore(this);
            SshProfileStore.SshIdentity identity = store.getIdentity(profile.getIdentityId());
            if (identity == null || !SshProfileStore.AUTH_PRIVATE_KEY.equals(identity.getAuthType())) {
                showToast(getString(R.string.oyster_ssh_web_key_required), true);
                return;
            }
            session = mTermuxTerminalSessionActivityClient.addSshSession(profile);
            if (session == null) return;
            target = CompanionTarget.manualRemote(uri);
            attachManualCompanion(session, target, uri.getHost());
            mCompanionExecutor.execute(() -> connectRemoteCompanion(session.mHandle, store, profile, target));
        } else {
            session = mTermuxTerminalSessionActivityClient.addNewSession(false, uri.getHost());
            if (session == null) return;
            target = CompanionTarget.manualLocal(url);
            attachManualCompanion(session, target, uri.getHost());
            publishCompanion(session.mHandle, target);
        }
        rememberRecentUrl(url);
    }

    private void attachManualCompanion(TerminalSession session, CompanionTarget target, String title) {
        mCompanionTargets.put(session.mHandle, target);
        saveCompanionTarget(session.mHandle, target);
        getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .putBoolean("companion_mode_" + session.mHandle, true)
            .putString("companion_title_" + session.mHandle, title == null ? getString(R.string.oyster_web) : title)
            .apply();
        persistSessions();
    }

    @Nullable
    private static String normalizeWebUrl(String value) {
        if (value == null) return null;
        String candidate = value.trim();
        if (candidate.isEmpty()) return null;
        if (!candidate.contains("://"))
            candidate = (candidate.startsWith("localhost") || candidate.startsWith("127.0.0.1") ||
                candidate.startsWith("[::1]")) ? "http://" + candidate : "https://" + candidate;
        Uri uri = Uri.parse(candidate);
        String scheme = uri.getScheme();
        return uri.getHost() != null && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
            ? uri.toString() : null;
    }

    private ArrayList<String> getRecentUrls() {
        ArrayList<String> urls = new ArrayList<>();
        try {
            JSONArray saved = new JSONArray(getSharedPreferences("oyster_ui", MODE_PRIVATE)
                .getString("recent_urls", "[]"));
            for (int i = 0; i < saved.length() && urls.size() < 8; i++) {
                String url = normalizeWebUrl(saved.optString(i, null));
                if (url != null && !urls.contains(url)) urls.add(url);
            }
        } catch (Exception ignored) {}
        return urls;
    }

    private void rememberRecentUrl(String url) {
        ArrayList<String> urls = getRecentUrls();
        urls.remove(url);
        urls.add(0, url);
        if (urls.size() > 8) urls.subList(8, urls.size()).clear();
        getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .putString("recent_urls", new JSONArray(urls).toString()).apply();
    }

    private void dismissRecentUrl(String url) {
        ArrayList<String> urls = getRecentUrls();
        urls.remove(url);
        getSharedPreferences("oyster_ui", MODE_PRIVATE).edit()
            .putString("recent_urls", new JSONArray(urls).toString()).apply();
    }

    private SshProfile findSshProfile(SshProfileStore store, ArrayList<SshProfile> profiles,
                                      String[] arguments) {
        if (arguments == null) return null;
        for (SshProfile profile : profiles) try {
            String[] expected = store.buildCommand(profile).getArguments();
            String destination = expected[expected.length - 1];
            if (Arrays.asList(arguments).contains(destination) &&
                Arrays.asList(arguments).contains(String.valueOf(profile.getPort()))) return profile;
        } catch (Exception ignored) {}
        return null;
    }

    private static final class RecentFolder {
        final String path;
        final String profileId;
        final String profileName;

        RecentFolder(String path, String profileId, String profileName) {
            this.path = path;
            this.profileId = profileId;
            this.profileName = profileName;
        }

        String key() {
            return (profileId == null ? "local:" : "ssh:" + profileId + ":") + path;
        }
    }

    private static final class RecentChoice {
        final String kind;
        final String title;
        final String summary;
        final String value;
        final RecentFolder folder;

        private RecentChoice(String kind, String title, String summary, String value, RecentFolder folder) {
            this.kind = kind;
            this.title = title;
            this.summary = summary;
            this.value = value;
            this.folder = folder;
        }

        static RecentChoice folder(RecentFolder folder) {
            String title = new File(folder.path).getName();
            if (title.isEmpty()) title = "/";
            String summary = folder.profileName == null ? folder.path : folder.profileName + " • " + folder.path;
            return new RecentChoice(folder.profileId == null ? "local" : "ssh", title, summary, null, folder);
        }

        static RecentChoice web(String url) {
            String host = Uri.parse(url).getHost();
            return new RecentChoice("web", host == null ? url : host, url, url, null);
        }
    }

    private void showSshSessionMenu() {
        ArrayList<SshProfile> profiles = new ArrayList<>(new SshProfileStore(this).listProfiles());
        if (profiles.isEmpty()) {
            openSshSettings();
            return;
        }
        CharSequence[] items = new CharSequence[profiles.size() + 1];
        for (int i = 0; i < profiles.size(); i++)
            items[i] = profiles.get(i).getDisplayName();
        items[items.length - 1] = getString(R.string.oyster_manage_ssh_profiles);
        com.termux.app.ui.OysterDialogs.list(this, R.string.oyster_ssh_profile, items, index -> {
            if (index == items.length - 1)
                openSshSettings();
            else mTermuxTerminalSessionActivityClient.addSshSession(profiles.get(index));
        }, null);
    }

    private void openSshSettings() {
        ActivityUtils.startActivity(this, new Intent(this, SettingsActivity.class)
            .putExtra(SettingsActivity.EXTRA_OPEN_SSH_SETTINGS, true));
    }

    private void pasteIntoTerminal(String text) {
        TerminalSession session = getCurrentSession();
        if (session != null && session.isRunning()) session.getEmulator().paste(text);
    }

    public static String shellQuote(String value) {
        return "'" + value.replace("'", "'\"'\"'") + "'";
    }

    public void refreshSessionTabs() {
        if (mSessionTabs == null) return;

        ArrayList<OysterSessionItem> items = new ArrayList<>();
        int selectedIndex = -1;
        if (mTermuxService != null) {
            TerminalSession current = getCurrentSession();
            for (int i = 0; i < mTermuxService.getTermuxSessionsSize(); i++) {
                TermuxSession termuxSession = mTermuxService.getTermuxSession(i);
                if (termuxSession == null) continue;
                TerminalSession session = termuxSession.getTerminalSession();
                String label = session.mSessionName;
                if (label == null || label.trim().isEmpty()) label = getString(R.string.terminal_tab_default, i + 1);
                CompanionTarget target = mCompanionTargets.get(session.mHandle);
                if (target == null) target = loadCompanionTarget(session.mHandle);
                boolean web = target != null && getSharedPreferences("oyster_ui", MODE_PRIVATE)
                    .getBoolean("companion_mode_" + session.mHandle, false);
                if (web) label = companionTitle(session, target);
                String title = session.getTitle();
                boolean running = session.isRunning();
                boolean failed = !running && session.getExitStatus() != 0;
                boolean ssh = (TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH + "/ssh")
                    .equals(termuxSession.getExecutionCommand().executable);
                items.add(new OysterSessionItem(label, title == null ? "" : title, running, failed, ssh, web));
                if (session == current) selectedIndex = i;
            }
        }

        mSessionTabs.setSessions(items, selectedIndex);
    }

    /** Bridge the custom terminal canvas to official Material dynamic-color roles. */
    public void applySystemTerminalColors() {
        Properties colors = new Properties();
        int foreground = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, Color.DKGRAY);
        int background = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerLow, Color.LTGRAY);
        int outerBackground = MaterialColors.getColor(this,
            ColorUtils.calculateLuminance(background) > 0.5 ?
                com.google.android.material.R.attr.colorSurfaceContainer :
                com.google.android.material.R.attr.colorSurfaceContainerLowest, background);
        int cursor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryFixedDim, foreground);
        colors.setProperty("foreground", toTerminalColor(foreground));
        colors.setProperty("background", toTerminalColor(background));
        colors.setProperty("cursor", toTerminalColor(cursor));

        int[] ansi = {0xff202124, 0xffd93025, 0xff188038, 0xffe37400, 0xff1a73e8, 0xffa142f4, 0xff007b83, 0xffdadce0,
            0xff5f6368, 0xffea4335, 0xff34a853, 0xfffbbc04, 0xff4285f4, 0xffc58af9, 0xff12b5cb, 0xffffffff};
        for (int i = 0; i < ansi.length; i++)
            colors.setProperty("color" + i, toTerminalColor(MaterialColors.harmonizeWithPrimary(this, ansi[i])));
        TerminalColors.COLOR_SCHEME.updateWith(colors);

        getWindow().setStatusBarColor(outerBackground);
        getWindow().setNavigationBarColor(outerBackground);
        int systemUiVisibility = getWindow().getDecorView().getSystemUiVisibility();
        boolean lightSurface = ColorUtils.calculateLuminance(outerBackground) > 0.5;
        if (lightSurface) systemUiVisibility |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        else systemUiVisibility &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (lightSurface) systemUiVisibility |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            else systemUiVisibility &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(systemUiVisibility);
        if (mTermuxActivityRootView != null) mTermuxActivityRootView.setBackgroundColor(outerBackground);
        ViewPager terminalToolbar = getTerminalToolbarViewPager();
        if (terminalToolbar != null) terminalToolbar.setBackgroundColor(outerBackground);

        if (mTermuxService != null) {
            for (TermuxSession termuxSession : mTermuxService.getTermuxSessions()) {
                TerminalSession session = termuxSession.getTerminalSession();
                if (session != null && session.getEmulator() != null) session.getEmulator().mColors.reset();
            }
        }
        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.updateBackgroundColor();
        if (mTerminalView != null) mTerminalView.onScreenUpdated();
    }

    private static String toTerminalColor(int color) {
        return String.format("#%06X", color & 0x00ffffff);
    }



    private void setTerminalToolbarView() {
        mTermuxTerminalExtraKeys = new TermuxTerminalExtraKeys(this, mTerminalView,
            mTermuxTerminalViewClient, mTermuxTerminalSessionActivityClient);

        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (mPreferences.shouldShowTerminalToolbar()) terminalToolbarViewPager.setVisibility(View.VISIBLE);

        ViewGroup.LayoutParams layoutParams = terminalToolbarViewPager.getLayoutParams();
        mTerminalToolbarDefaultHeight = layoutParams.height;

        setTerminalToolbarHeight();

        terminalToolbarViewPager.setAdapter(new TerminalToolbarViewPager.PageAdapter(this));
    }

    private void setTerminalToolbarHeight() {
        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (terminalToolbarViewPager == null) return;

        // The Compose extra-keys bar flattens all configured rows into one scrollable strip.
        int extraKeysRowCount = 0;
        if (mTermuxTerminalExtraKeys.getExtraKeysInfo() != null &&
            mTermuxTerminalExtraKeys.getExtraKeysInfo().getMatrix().length > 0)
            extraKeysRowCount = 1;

        ViewGroup.LayoutParams layoutParams = terminalToolbarViewPager.getLayoutParams();
        layoutParams.height = Math.round(mTerminalToolbarDefaultHeight *
            extraKeysRowCount *
            mProperties.getTerminalToolbarHeightScaleFactor());
        terminalToolbarViewPager.setLayoutParams(layoutParams);
    }

    public void toggleTerminalToolbar() {
        final ViewPager terminalToolbarViewPager = getTerminalToolbarViewPager();
        if (terminalToolbarViewPager == null) return;

        final boolean showNow = mPreferences.toogleShowTerminalToolbar();
        Logger.showToast(this, (showNow ? getString(R.string.msg_enabling_terminal_toolbar) : getString(R.string.msg_disabling_terminal_toolbar)), true);
        terminalToolbarViewPager.setVisibility(showNow ? View.VISIBLE : View.GONE);
    }



    private void setSettingsButtonView() {
        // Drawer chrome is Compose now; see setTermuxSessionsListView().
    }

    private void setNewSessionButtonView() {
        // Drawer chrome is Compose now; see setTermuxSessionsListView().
    }

    private void setToggleKeyboardView() {
        // Drawer chrome is Compose now; see setTermuxSessionsListView().
    }





    @Override
    public void onBackPressed() {
        if (mSessionPicker != null && mSessionPicker.getVisibility() == View.VISIBLE) {
            dismissNewSessionPicker();
            return;
        }
        if (mWebView != null && mWebView.getVisibility() == View.VISIBLE) {
            if (mWebView.canGoBack()) mWebView.goBack();
            else showTerminalMode(true);
            return;
        }
        finishActivityIfNotFinishing();
    }

    public void openSettings() {
        ActivityUtils.startActivity(this, new Intent(this, SettingsActivity.class));
    }

    public void finishActivityIfNotFinishing() {
        // prevent duplicate calls to finish() if called from multiple places
        if (!TermuxActivity.this.isFinishing()) {
            finish();
        }
    }

    /** Show a toast and dismiss the last one if still visible. */
    public void showToast(String text, boolean longDuration) {
        if (text == null || text.isEmpty()) return;
        if (mLastToast != null) mLastToast.cancel();
        mLastToast = Toast.makeText(TermuxActivity.this, text, longDuration ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT);
        mLastToast.setGravity(Gravity.TOP, 0, 0);
        mLastToast.show();
    }



    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenuInfo menuInfo) {
        TerminalSession currentSession = getCurrentSession();
        if (currentSession == null) return;

        boolean autoFillEnabled = mTerminalView.isAutoFillEnabled();

        menu.add(Menu.NONE, CONTEXT_MENU_SELECT_URL_ID, Menu.NONE, R.string.action_select_url);
        menu.add(Menu.NONE, CONTEXT_MENU_SHARE_TRANSCRIPT_ID, Menu.NONE, R.string.action_share_transcript);
        if (!DataUtils.isNullOrEmpty(mTerminalView.getStoredSelectedText()))
            menu.add(Menu.NONE, CONTEXT_MENU_SHARE_SELECTED_TEXT, Menu.NONE, R.string.action_share_selected_text);
        if (autoFillEnabled)
            menu.add(Menu.NONE, CONTEXT_MENU_AUTOFILL_USERNAME, Menu.NONE, R.string.action_autofill_username);
        if (autoFillEnabled)
            menu.add(Menu.NONE, CONTEXT_MENU_AUTOFILL_PASSWORD, Menu.NONE, R.string.action_autofill_password);
        menu.add(Menu.NONE, CONTEXT_MENU_RESET_TERMINAL_ID, Menu.NONE, R.string.action_reset_terminal);
        menu.add(Menu.NONE, CONTEXT_MENU_KILL_PROCESS_ID, Menu.NONE, getResources().getString(R.string.action_kill_process, getCurrentSession().getPid())).setEnabled(currentSession.isRunning());
        menu.add(Menu.NONE, CONTEXT_MENU_STYLING_ID, Menu.NONE, R.string.action_style_terminal);
        menu.add(Menu.NONE, CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON, Menu.NONE, R.string.action_toggle_keep_screen_on).setCheckable(true).setChecked(mPreferences.shouldKeepScreenOn());
        menu.add(Menu.NONE, CONTEXT_MENU_HELP_ID, Menu.NONE, R.string.action_open_help);
        menu.add(Menu.NONE, CONTEXT_MENU_SETTINGS_ID, Menu.NONE, R.string.action_open_settings);
        menu.add(Menu.NONE, CONTEXT_MENU_REPORT_ID, Menu.NONE, R.string.action_report_issue);
    }

    /** Hook system menu to show context menu instead. */
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        mTerminalView.showContextMenu();
        return false;
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        TerminalSession session = getCurrentSession();

        switch (item.getItemId()) {
            case CONTEXT_MENU_SELECT_URL_ID:
                mTermuxTerminalViewClient.showUrlSelection();
                return true;
            case CONTEXT_MENU_SHARE_TRANSCRIPT_ID:
                mTermuxTerminalViewClient.shareSessionTranscript();
                return true;
            case CONTEXT_MENU_SHARE_SELECTED_TEXT:
                mTermuxTerminalViewClient.shareSelectedText();
                return true;
            case CONTEXT_MENU_AUTOFILL_USERNAME:
                mTerminalView.requestAutoFillUsername();
                return true;
            case CONTEXT_MENU_AUTOFILL_PASSWORD:
                mTerminalView.requestAutoFillPassword();
                return true;
            case CONTEXT_MENU_RESET_TERMINAL_ID:
                onResetTerminalSession(session);
                return true;
            case CONTEXT_MENU_KILL_PROCESS_ID:
                showKillSessionDialog(session);
                return true;
            case CONTEXT_MENU_STYLING_ID:
                showStylingDialog();
                return true;
            case CONTEXT_MENU_TOGGLE_KEEP_SCREEN_ON:
                toggleKeepScreenOn();
                return true;
            case CONTEXT_MENU_HELP_ID:
                ActivityUtils.startActivity(this, new Intent(this, HelpActivity.class));
                return true;
            case CONTEXT_MENU_SETTINGS_ID:
                ActivityUtils.startActivity(this, new Intent(this, SettingsActivity.class));
                return true;
            case CONTEXT_MENU_REPORT_ID:
                mTermuxTerminalViewClient.reportIssueFromTranscript();
                return true;
            default:
                return super.onContextItemSelected(item);
        }
    }

    @Override
    public void onContextMenuClosed(Menu menu) {
        super.onContextMenuClosed(menu);
        // onContextMenuClosed() is triggered twice if back button is pressed to dismiss instead of tap for some reason
        mTerminalView.onContextMenuClosed(menu);
    }

    private void showKillSessionDialog(TerminalSession session) {
        if (session == null) return;

        com.termux.app.ui.OysterDialogs.confirmation(this, -1, R.string.title_confirm_kill_process,
            android.R.string.yes, session::finishIfRunning, android.R.string.no, null, true);
    }

    private void onResetTerminalSession(TerminalSession session) {
        if (session != null) {
            session.reset();
            showToast(getResources().getString(R.string.msg_terminal_reset), true);

            if (mTermuxTerminalSessionActivityClient != null)
                mTermuxTerminalSessionActivityClient.onResetTerminalSession();
        }
    }

    private void showStylingDialog() {
        Intent stylingIntent = new Intent();
        stylingIntent.setClassName(TermuxConstants.TERMUX_STYLING_PACKAGE_NAME, TermuxConstants.TERMUX_STYLING_APP.TERMUX_STYLING_ACTIVITY_NAME);
        try {
            startActivity(stylingIntent);
        } catch (ActivityNotFoundException | IllegalArgumentException e) {
            // The startActivity() call is not documented to throw IllegalArgumentException.
            // However, crash reporting shows that it sometimes does, so catch it here.
            com.termux.app.ui.OysterDialogs.confirmation(this, -1, R.string.error_styling_not_installed,
                R.string.action_styling_install,
                () -> ActivityUtils.startActivity(this, new Intent(Intent.ACTION_VIEW, Uri.parse(TermuxConstants.TERMUX_STYLING_FDROID_PACKAGE_URL))),
                android.R.string.cancel, null, false);
        }
    }
    private void toggleKeepScreenOn() {
        if (mTerminalView.getKeepScreenOn()) {
            mTerminalView.setKeepScreenOn(false);
            mPreferences.setKeepScreenOn(false);
        } else {
            mTerminalView.setKeepScreenOn(true);
            mPreferences.setKeepScreenOn(true);
        }
    }



    /**
     * For processes to access primary external storage (/sdcard, /storage/emulated/0, ~/storage/shared),
     * termux needs to be granted legacy WRITE_EXTERNAL_STORAGE or MANAGE_EXTERNAL_STORAGE permissions
     * if targeting targetSdkVersion 30 (android 11) and running on sdk 30 (android 11) and higher.
     */
    public void requestStoragePermission(boolean isPermissionCallback) {
        new Thread() {
            @Override
            public void run() {
                // Do not ask for permission again
                int requestCode = isPermissionCallback ? -1 : PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION;

                // If permission is granted, then also setup storage symlinks.
                if(PermissionUtils.checkAndRequestLegacyOrManageExternalStoragePermission(
                    TermuxActivity.this, requestCode, !isPermissionCallback)) {
                    if (isPermissionCallback)
                        Logger.logInfoAndShowToast(TermuxActivity.this, LOG_TAG,
                            getString(com.termux.shared.R.string.msg_storage_permission_granted_on_request));

                    TermuxInstaller.setupStorageSymlinks(TermuxActivity.this);
                } else {
                    if (isPermissionCallback)
                        Logger.logInfoAndShowToast(TermuxActivity.this, LOG_TAG,
                            getString(com.termux.shared.R.string.msg_storage_permission_not_granted_on_request));
                }
            }
        }.start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        Logger.logVerbose(LOG_TAG, "onActivityResult: requestCode: " + requestCode + ", resultCode: "  + resultCode + ", data: "  + IntentUtils.getIntentString(data));
        if (requestCode == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) {
            requestStoragePermission(true);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        Logger.logVerbose(LOG_TAG, "onRequestPermissionsResult: requestCode: " + requestCode + ", permissions: "  + Arrays.toString(permissions) + ", grantResults: "  + Arrays.toString(grantResults));
        if (requestCode == PermissionUtils.REQUEST_GRANT_STORAGE_PERMISSION) {
            requestStoragePermission(true);
        }
    }



    public int getNavBarHeight() {
        return mNavBarHeight;
    }

    public TermuxActivityRootView getTermuxActivityRootView() {
        return mTermuxActivityRootView;
    }

    public View getTermuxActivityBottomSpaceView() {
        return mTermuxActivityBottomSpaceView;
    }

    public OysterExtraKeysBar getExtraKeysView() {
        return mExtraKeysView;
    }

    public TermuxTerminalExtraKeys getTermuxTerminalExtraKeys() {
        return mTermuxTerminalExtraKeys;
    }

    public void setExtraKeysView(OysterExtraKeysBar extraKeysView) {
        mExtraKeysView = extraKeysView;
        syncCompanionChrome();
    }

    public DrawerLayout getDrawer() {
        return (DrawerLayout) findViewById(R.id.drawer_layout);
    }


    public ViewPager getTerminalToolbarViewPager() {
        return (ViewPager) findViewById(R.id.terminal_toolbar_view_pager);
    }

    public float getTerminalToolbarDefaultHeight() {
        return mTerminalToolbarDefaultHeight;
    }

    public void termuxSessionListNotifyUpdated() {
        refreshSessionTabs();
        persistSessions();
    }

    public boolean isVisible() {
        return mIsVisible;
    }

    public boolean isOnResumeAfterOnCreate() {
        return mIsOnResumeAfterOnCreate;
    }

    public boolean isActivityRecreated() {
        return mIsActivityRecreated;
    }



    public TermuxService getTermuxService() {
        return mTermuxService;
    }

    public TerminalView getTerminalView() {
        return mTerminalView;
    }

    public TermuxTerminalViewClient getTermuxTerminalViewClient() {
        return mTermuxTerminalViewClient;
    }

    public TermuxTerminalSessionActivityClient getTermuxTerminalSessionClient() {
        return mTermuxTerminalSessionActivityClient;
    }

    @Nullable
    public TerminalSession getCurrentSession() {
        if (mTerminalView != null)
            return mTerminalView.getCurrentSession();
        else
            return null;
    }

    public TermuxAppSharedPreferences getPreferences() {
        return mPreferences;
    }

    public TermuxAppSharedProperties getProperties() {
        return mProperties;
    }




    public static void updateTermuxActivityStyling(Context context, boolean recreateActivity) {
        // Make sure that terminal styling is always applied.
        Intent stylingIntent = new Intent(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
        stylingIntent.putExtra(TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, recreateActivity);
        context.sendBroadcast(stylingIntent);
    }

    private void registerTermuxActivityBroadcastReceiver() {
        IntentFilter intentFilter = new IntentFilter();
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH);
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_RELOAD_STYLE);
        intentFilter.addAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS);

        registerReceiver(mTermuxActivityBroadcastReceiver, intentFilter);
    }

    private void unregisterTermuxActivityBroadcastReceiver() {
        unregisterReceiver(mTermuxActivityBroadcastReceiver);
    }

    private void fixTermuxActivityBroadcastReceiverIntent(Intent intent) {
        if (intent == null) return;

        String extraReloadStyle = intent.getStringExtra(TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE);
        if ("storage".equals(extraReloadStyle)) {
            intent.removeExtra(TERMUX_ACTIVITY.EXTRA_RELOAD_STYLE);
            intent.setAction(TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS);
        }
    }

    class TermuxActivityBroadcastReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;

            if (mIsVisible) {
                fixTermuxActivityBroadcastReceiverIntent(intent);

                switch (intent.getAction()) {
                    case TERMUX_ACTIVITY.ACTION_NOTIFY_APP_CRASH:
                        Logger.logDebug(LOG_TAG, "Received intent to notify app crash");
                        TermuxCrashUtils.notifyAppCrashFromCrashLogFile(context, LOG_TAG);
                        return;
                    case TERMUX_ACTIVITY.ACTION_RELOAD_STYLE:
                        Logger.logDebug(LOG_TAG, "Received intent to reload styling");
                        reloadActivityStyling(intent.getBooleanExtra(TERMUX_ACTIVITY.EXTRA_RECREATE_ACTIVITY, true));
                        return;
                    case TERMUX_ACTIVITY.ACTION_REQUEST_PERMISSIONS:
                        Logger.logDebug(LOG_TAG, "Received intent to request storage permissions");
                        requestStoragePermission(false);
                        return;
                    default:
                }
            }
        }
    }

    private void reloadActivityStyling(boolean recreateActivity) {
        if (mProperties != null) {
            reloadProperties();

            if (mExtraKeysView != null) {
                mExtraKeysView.reloadButtons(mTermuxTerminalExtraKeys.getExtraKeysInfo());
            }

            // Update NightMode.APP_NIGHT_MODE
            TermuxThemeUtils.setAppNightMode(mProperties.getNightMode());
        }

        setMargins();
        setTerminalToolbarHeight();

        FileReceiverActivity.updateFileReceiverActivityComponentsState(this);

        if (mTermuxTerminalSessionActivityClient != null)
            mTermuxTerminalSessionActivityClient.onReloadActivityStyling();

        if (mTermuxTerminalViewClient != null)
            mTermuxTerminalViewClient.onReloadActivityStyling();

        // To change the activity and drawer theme, activity needs to be recreated.
        // It will destroy the activity, including all stored variables and views, and onCreate()
        // will be called again. Extra keys input text, terminal sessions and transcripts will be preserved.
        if (recreateActivity) {
            Logger.logDebug(LOG_TAG, "Recreating activity");
            TermuxActivity.this.recreate();
        }
    }



    public static void startTermuxActivity(@NonNull final Context context) {
        ActivityUtils.startActivity(context, newInstance(context));
    }

    public static Intent newInstance(@NonNull final Context context) {
        Intent intent = new Intent(context, TermuxActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return intent;
    }

}
