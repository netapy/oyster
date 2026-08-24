package com.termux.app.terminal.io;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.viewpager.widget.PagerAdapter;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.ui.OysterExtraKeysBar;

public class TerminalToolbarViewPager {

    public static class PageAdapter extends PagerAdapter {

        final TermuxActivity mActivity;

        public PageAdapter(TermuxActivity activity) {
            this.mActivity = activity;
        }

        @Override
        public int getCount() {
            return 1;
        }

        @Override
        public boolean isViewFromObject(@NonNull View view, @NonNull Object object) {
            return view == object;
        }

        @NonNull
        @Override
        public Object instantiateItem(@NonNull ViewGroup collection, int position) {
            LayoutInflater inflater = LayoutInflater.from(mActivity);
            View layout = inflater.inflate(R.layout.view_terminal_toolbar_extra_keys, collection, false);
            OysterExtraKeysBar extraKeysBar = (OysterExtraKeysBar) layout;
            extraKeysBar.setOnExtraKeyListener(button ->
                mActivity.getTermuxTerminalExtraKeys().onExtraKeyButtonClick(null, button, null));
            extraKeysBar.setOnFilesClickListener(mActivity::showFileExplorer);
            extraKeysBar.setOnWebClickListener(mActivity::toggleCompanionView);
            extraKeysBar.setOnOpenWebListener(mActivity::openWebPortal);
            extraKeysBar.setOnKeyboardToggleListener(() ->
                mActivity.getTermuxTerminalViewClient().onToggleSoftKeyboardRequest());
            mActivity.setExtraKeysView(extraKeysBar);
            extraKeysBar.reloadButtons(mActivity.getTermuxTerminalExtraKeys().getExtraKeysInfo());

            // apply extra keys fix if enabled in prefs
            if (mActivity.getProperties().isUsingFullScreen() && mActivity.getProperties().isUsingFullScreenWorkAround()) {
                FullScreenWorkAround.apply(mActivity);
            }
            collection.addView(layout);
            return layout;
        }

        @Override
        public void destroyItem(@NonNull ViewGroup collection, int position, @NonNull Object view) {
            collection.removeView((View) view);
        }

    }
}
