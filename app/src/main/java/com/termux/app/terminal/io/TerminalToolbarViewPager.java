package com.termux.app.terminal.io;

import com.termux.app.browser.OverlayDialogWindow;
import android.app.AlertDialog;
import android.content.Context;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager.widget.PagerAdapter;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.handedness.Handedness;
import com.termux.app.handedness.TextInputHistoryRowHandednessLayout;
import com.termux.app.terminal.MaxHeightScrollView;
import com.termux.app.terminal.SessionGenuineReplyRecorder;
import com.termux.app.terminal.SessionNewActivityStore;
import com.termux.app.terminal.TermuxTerminalSessionActivityClient;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.extrakeys.ExtraKeysView;
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences;
import com.termux.terminal.TerminalSession;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TerminalToolbarViewPager {

    public static class PageAdapter extends PagerAdapter {

        final TermuxActivity mActivity;
        String mSavedTextInput;

        private final Map<TerminalSession, String> mSessionTextInputs = new HashMap<>();

        static final int SUBMITTED_TEXT_INPUT_HISTORY_SIZE = 5;
        private final PinnedTextInputHistorySerializer mPinnedTextInputHistorySerializer = new PinnedTextInputHistorySerializer();
        private final SubmittedTextInputHistory mSubmittedTextInputHistory;
        @Nullable
        private SubmittedTextInputHistoryAdapter mOpenSubmittedTextInputHistoryAdapter;

        public PageAdapter(TermuxActivity activity, String savedTextInput) {
            this.mActivity = activity;
            this.mSavedTextInput = savedTextInput;
            this.mSubmittedTextInputHistory = new SubmittedTextInputHistory(
                SUBMITTED_TEXT_INPUT_HISTORY_SIZE, loadPersistedPinnedTextInputHistory(activity));
        }

        private List<String> loadPersistedPinnedTextInputHistory(TermuxActivity activity) {
            TermuxAppSharedPreferences preferences = activity.getPreferences();
            String serialized = preferences == null ? null : preferences.getPinnedTextInputHistory();
            return mPinnedTextInputHistorySerializer.deserialize(serialized);
        }

        private void persistPinnedTextInputHistory() {
            TermuxAppSharedPreferences preferences = mActivity.getPreferences();
            if (preferences == null) return;
            preferences.setPinnedTextInputHistory(
                mPinnedTextInputHistorySerializer.serialize(mSubmittedTextInputHistory.getPinnedEntries()));
        }

        public void saveTextInputForSession(@Nullable TerminalSession session) {
            if (session == null) return;
            EditText editText = mActivity.getTerminalToolbarTextInput();
            if (editText == null) return;
            mSessionTextInputs.put(session, editText.getText().toString());
        }

        public void restoreTextInputForSession(@Nullable TerminalSession session) {
            EditText editText = mActivity.getTerminalToolbarTextInput();
            if (editText == null) return;
            String text = session == null ? null : mSessionTextInputs.get(session);
            editText.setText(text == null ? "" : text);
        }

        public void removeTextInputForSession(@Nullable TerminalSession session) {
            if (session == null) return;
            mSessionTextInputs.remove(session);
        }

        void addSubmittedTextInputToHistory(String submittedTextInput) {
            mSubmittedTextInputHistory.add(submittedTextInput);
        }

        public void setupTextInputRow(final View textInputRow) {
            final EditText editText = textInputRow.findViewById(R.id.terminal_toolbar_text_input);
            editText.setHorizontallyScrolling(false);
            editText.setMaxLines(3);

            if (mSavedTextInput != null) {
                editText.setText(mSavedTextInput);
                TerminalSession currentSession = mActivity.getCurrentSession();
                if (currentSession != null) mSessionTextInputs.put(currentSession, mSavedTextInput);
                mSavedTextInput = null;
            } else {
                TerminalSession currentSession = mActivity.getCurrentSession();
                String text = currentSession == null ? null : mSessionTextInputs.get(currentSession);
                if (text != null) editText.setText(text);
            }

            ImageButton sendButton = textInputRow.findViewById(R.id.terminal_toolbar_enter_button);
            final TerminalEnterKeyController enterKeyController =
                new TerminalEnterKeyController(mActivity, sendButton);

            editText.setOnEditorActionListener((v, actionId, event) -> {
                boolean shouldSubmit = ToolbarTextInputSubmitDecision.shouldSubmitForEditorAction(actionId, event != null);
                if (shouldSubmit) {
                    enterKeyController.submit(editText, this);
                }
                return shouldSubmit;
            });

            editText.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN
                    && event.hasNoModifiers()) {
                    enterKeyController.submit(editText, this);
                    return true;
                }
                return false;
            });

            ImageButton historyButton = textInputRow.findViewById(R.id.terminal_toolbar_text_input_history_button);
            historyButton.setOnClickListener(v -> showSubmittedTextInputHistory(editText));
        }

        public boolean commitTextInputToTerminal(final EditText editText) {
            TerminalSession session = mActivity.getCurrentSession();
            boolean ownerContentSubmitted = false;
            if (session != null) {
                String submittedTextInput = editText.getText().toString();
                addSubmittedTextInputToHistory(submittedTextInput);
                if (session.isRunning()) {
                    if (ToolbarTextInputEncoder.hasContentToSend(submittedTextInput)) {
                        session.getEmulator().paste(ToolbarTextInputEncoder.textToSend(submittedTextInput));
                        ownerContentSubmitted = true;
                    }
                } else if (mActivity.getTermuxTerminalSessionClient().decideFinishedSessionEnterAction(session).isReconnect()) {
                    boolean reconnected = mActivity.getTermuxTerminalSessionClient()
                        .reconnectFinishedSessionInPlace(session, submittedTextInput);
                    if (ReconnectSubmitReplyDecision.shouldRecordReply(reconnected, submittedTextInput)) {
                        recordUserInputForSession(mActivity.getCurrentSession());
                    }
                } else {
                    mActivity.getTermuxTerminalSessionClient().removeFinishedSession(session);
                }
                editText.setText("");
                mSessionTextInputs.remove(session);
            }
            return ownerContentSubmitted;
        }

        private void recordUserInputForSession(@Nullable TerminalSession session) {
            SessionNewActivityStore store = mActivity.getSessionNewActivityStore();
            if (store == null) return;
            new SessionGenuineReplyRecorder(
                store,
                sessionName -> mActivity.deleteAnsweredOwnerCallsOfSession(sessionName),
                () -> {
                    TermuxTerminalSessionActivityClient sessionClient =
                        mActivity.getTermuxTerminalSessionClient();
                    if (sessionClient != null) sessionClient.updateSessionNameOverlay();
                }
            ).recordReply(session, System.currentTimeMillis(), session == mActivity.getCurrentSession());
        }

        void showSubmittedTextInputHistory(final EditText editText) {
            if (mSubmittedTextInputHistory.isEmpty()) {
                Logger.showToast(mActivity, mActivity.getString(R.string.msg_toolbar_text_input_history_empty), true);
                return;
            }

            final AlertDialog[] openDialog = new AlertDialog[1];
            final SubmittedTextInputHistoryAdapter adapter = new SubmittedTextInputHistoryAdapter(
                mActivity, mActivity.getCurrentHandedness(), mSubmittedTextInputHistory, this::persistPinnedTextInputHistory,
                entry -> {
                    HistoryEntryRestore.into(editText, entry);
                    openDialog[0].dismiss();
                });
            openDialog[0] = OverlayDialogWindow.showDismissibleOnTouchOutside(mActivity, new AlertDialog.Builder(mActivity)
                .setTitle(R.string.title_toolbar_text_input_history_dialog)
                .setAdapter(adapter, (dialog, which) ->
                    HistoryEntryRestore.into(editText, adapter.getItem(which))));
            mOpenSubmittedTextInputHistoryAdapter = adapter;
            openDialog[0].setOnDismissListener(dismissed -> {
                if (mOpenSubmittedTextInputHistoryAdapter == adapter) mOpenSubmittedTextInputHistoryAdapter = null;
            });
        }

        public void onHandednessChanged(@NonNull Handedness handedness) {
            if (mOpenSubmittedTextInputHistoryAdapter != null) {
                mOpenSubmittedTextInputHistoryAdapter.setHandedness(handedness);
            }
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
            ExtraKeysView extraKeysView = (ExtraKeysView) layout;
            extraKeysView.setExtraKeysViewClient(mActivity.getTermuxTerminalExtraKeys());
            extraKeysView.setButtonTextAllCaps(mActivity.getProperties().shouldExtraKeysTextBeAllCaps());
            mActivity.setExtraKeysView(extraKeysView);
            extraKeysView.reload(mActivity.getTermuxTerminalExtraKeys().getExtraKeysInfo(),
                mActivity.getTerminalToolbarDefaultHeight());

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

    public interface HistoryEntryRestoreListener {
        void onEntryChosenForRestore(@NonNull String entry);
    }

    static final class SubmittedTextInputHistoryAdapter extends BaseAdapter {

        private final Context mContext;
        private Handedness mHandedness;
        private final SubmittedTextInputHistory mHistory;
        private final Runnable mOnPinnedChanged;
        private final HistoryEntryRestoreListener mOnEntryChosenForRestore;
        private final LayoutInflater mInflater;
        private List<String> mOrderedEntries;

        SubmittedTextInputHistoryAdapter(@NonNull Context context,
                                         @NonNull Handedness handedness,
                                         @NonNull SubmittedTextInputHistory history,
                                         @NonNull Runnable onPinnedChanged,
                                         @NonNull HistoryEntryRestoreListener onEntryChosenForRestore) {
            mContext = context;
            mHandedness = handedness;
            mHistory = history;
            mOnPinnedChanged = onPinnedChanged;
            mOnEntryChosenForRestore = onEntryChosenForRestore;
            mInflater = LayoutInflater.from(context);
            mOrderedEntries = history.getOrderedEntries();
        }

        void setHandedness(@NonNull Handedness handedness) {
            mHandedness = handedness;
            notifyDataSetChanged();
        }

        @Override
        public int getCount() {
            return mOrderedEntries.size();
        }

        @NonNull
        @Override
        public String getItem(int position) {
            return mOrderedEntries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            View row = convertView != null
                ? convertView
                : mInflater.inflate(R.layout.item_toolbar_text_input_history, parent, false);
            new TextInputHistoryRowHandednessLayout().apply(row, mHandedness);
            final String entry = getItem(position);
            ImageButton restoreButton =
                row.findViewById(R.id.toolbar_text_input_history_restore_button);
            restoreButton.setContentDescription(
                mContext.getString(R.string.action_toolbar_text_input_history_restore));
            restoreButton.setOnClickListener(v -> mOnEntryChosenForRestore.onEntryChosenForRestore(entry));
            TextView entryView = row.findViewById(R.id.toolbar_text_input_history_entry);
            entryView.setText(entry);
            MaxHeightScrollView entryScroll =
                row.findViewById(R.id.toolbar_text_input_history_entry_scroll);
            HistoryEntryScrollBinder.bind(entryScroll, entryView);
            ImageButton pinButton = row.findViewById(R.id.toolbar_text_input_history_pin_button);
            boolean pinned = mHistory.isPinned(entry);
            pinButton.setImageResource(pinned
                ? R.drawable.ic_browser_bookmark_star_filled
                : R.drawable.ic_browser_bookmark_star_outline);
            pinButton.setContentDescription(mContext.getString(pinned
                ? R.string.action_toolbar_text_input_history_unpin
                : R.string.action_toolbar_text_input_history_pin));
            pinButton.setOnClickListener(v -> {
                mHistory.togglePin(entry);
                mOnPinnedChanged.run();
                refresh();
            });
            ImageButton editButton = row.findViewById(R.id.toolbar_text_input_history_edit_button);
            editButton.setVisibility(pinned ? View.VISIBLE : View.GONE);
            editButton.setContentDescription(
                mContext.getString(R.string.action_toolbar_text_input_history_edit));
            editButton.setOnClickListener(v -> new PinnedTextInputHistoryEditPrompt(
                mContext, mHistory, () -> {
                    mOnPinnedChanged.run();
                    refresh();
                }).promptEdit(entry));
            return row;
        }

        private void refresh() {
            mOrderedEntries = mHistory.getOrderedEntries();
            notifyDataSetChanged();
        }
    }

}
