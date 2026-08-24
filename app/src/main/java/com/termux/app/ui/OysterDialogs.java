package com.termux.app.ui;

import android.app.Activity;

import com.termux.R;

/**
 * Java bridge to the Compose Material 3 dialog host.
 */
public final class OysterDialogs {

    public interface TextSetListener {
        void onTextSet(String text);
    }

    public interface ItemListener {
        void onItem(int index);
    }

    public interface HttpAuthListener {
        void onSet(String username, String password);
    }

    private OysterDialogs() {}

    public static void textInput(Activity activity, int titleText, String initialText,
                                 int positiveButtonText, final TextSetListener onPositive,
                                 int neutralButtonText, final TextSetListener onNeutral) {
        OysterDialogHostView host = activity.findViewById(R.id.oyster_dialog_host);
        if (host == null)
            throw new IllegalStateException("Oyster dialog host is missing from the activity layout");

        OnDialogTextSetListener neutralListener = onNeutral == null ? null : onNeutral::onTextSet;
        host.showTextInput(titleText, initialText, positiveButtonText, onPositive::onTextSet,
            neutralButtonText, neutralListener);
    }

    public static void message(Activity activity, int titleText, int messageText) {
        confirmation(activity, titleText, messageText, android.R.string.ok, null, -1, null, false);
    }

    public static void confirmation(Activity activity, int titleText, int messageText,
                                    int positiveButtonText, Runnable onPositive,
                                    int negativeButtonText, Runnable onNegative, boolean warning) {
        OysterDialogHostView host = activity.findViewById(R.id.oyster_dialog_host);
        if (host == null)
            throw new IllegalStateException("Oyster dialog host is missing from the activity layout");

        host.showMessage(titleText, messageText, positiveButtonText, onPositive,
            negativeButtonText, onNegative, warning);
    }

    public static void httpAuth(Activity activity, String initialUsername,
                                final HttpAuthListener onPositive, Runnable onCancel) {
        OysterDialogHostView host = activity.findViewById(R.id.oyster_dialog_host);
        if (host == null)
            throw new IllegalStateException("Oyster dialog host is missing from the activity layout");
        host.showHttpAuth(initialUsername, onPositive::onSet, onCancel);
    }

    public static void list(Activity activity, int titleText, CharSequence[] items,
                            final ItemListener onClick, final ItemListener onLongClick) {
        OysterDialogHostView host = activity.findViewById(R.id.oyster_dialog_host);
        if (host == null)
            throw new IllegalStateException("Oyster dialog host is missing from the activity layout");

        OnDialogItemListener longClickListener = onLongClick == null ? null : onLongClick::onItem;
        host.showList(titleText, items, onClick::onItem, longClickListener);
    }

    public static void progress(Activity activity, int messageText) {
        OysterDialogHostView host = activity.findViewById(R.id.oyster_dialog_host);
        if (host == null)
            throw new IllegalStateException("Oyster dialog host is missing from the activity layout");
        host.showProgress(messageText);
    }

    public static void dismissProgress(Activity activity) {
        OysterDialogHostView host = activity.findViewById(R.id.oyster_dialog_host);
        if (host != null) host.dismissProgress();
    }
}
