package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.BottomSheetCommon;
import com.garethevans.church.opensongtablet.databinding.BottomSheetMergeShortLinesBinding;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

public class MergeShortLinesBottomSheet extends BottomSheetCommon {

    private BottomSheetMergeShortLinesBinding myView;
    private MainActivityInterface mainActivityInterface;
    private final EditSongFragmentLyrics openingFragment;
    private String editorLyrics = "";
    private String sourceLyrics = "";
    private int selectionStart;
    private int selectionEnd;
    private boolean hasSelection;
    private boolean editingAsChoPro;
    private String previewLyrics = "";
    private String previewEditorLyrics = "";
    private int maxLength = ShortLineMerger.DEFAULT_MAX_LENGTH;

    public MergeShortLinesBottomSheet() {
        openingFragment = null;
        try {
            dismiss();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    MergeShortLinesBottomSheet(EditSongFragmentLyrics openingFragment) {
        this.openingFragment = openingFragment;
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mainActivityInterface = (MainActivityInterface) context;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        myView = BottomSheetMergeShortLinesBinding.inflate(inflater, container, false);
        myView.dialogHeading.setClose(this);

        if (openingFragment != null) {
            openingFragment.commitPendingLyrics();
            editorLyrics = openingFragment.getEditorLyrics();
            selectionStart = openingFragment.getEditorSelectionStart();
            selectionEnd = openingFragment.getEditorSelectionEnd();
            hasSelection = selectionEnd > selectionStart && selectionStart >= 0;
            editingAsChoPro = mainActivityInterface.getTempSong() != null
                    && mainActivityInterface.getTempSong().getEditingAsChoPro();
            sourceLyrics = editingAsChoPro
                    ? mainActivityInterface.getConvertChoPro().fromChordProToOpenSong(editorLyrics)
                    : editorLyrics;
        }

        maxLength = ShortLineMerger.clampMaxLength(mainActivityInterface.getPreferences()
                .getMyPreferenceInt("mergeShortLinesMaxLength", ShortLineMerger.DEFAULT_MAX_LENGTH));
        myView.maxLength.setText(String.valueOf(maxLength));
        myView.scopeInfo.setText(getString(hasSelection
                ? R.string.merge_short_lines_scope_selection
                : R.string.merge_short_lines_scope_all));
        setupPreviewText();
        refreshPreview();

        myView.maxLength.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                refreshPreview();
            }
        });
        myView.cancelMerge.setOnClickListener(v -> dismiss());
        myView.applyMerge.setOnClickListener(v -> applyMerge());

        return myView.getRoot();
    }

    private void setupPreviewText() {
        myView.previewText.setGravity(Gravity.START);
        myView.previewText.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        myView.previewText.setHorizontallyScrolling(true);
        myView.previewText.setSingleLine(false);
        myView.previewText.setMaxLines(Integer.MAX_VALUE);
        Typeface mono = Typeface.MONOSPACE;
        if (mainActivityInterface.getMyFonts() != null
                && mainActivityInterface.getMyFonts().getMonoFont() != null) {
            mono = mainActivityInterface.getMyFonts().getMonoFont();
        }
        myView.previewText.setTypeface(mono);
    }

    private void showPreviewText(String text) {
        myView.previewText.setText(text);
        myView.previewHorizontalScroll.scrollTo(0, 0);
        myView.previewVerticalScroll.scrollTo(0, 0);
    }

    private void refreshPreview() {
        maxLength = readMaxLength();
        if (hasSelection && editingAsChoPro) {
            int start = Math.max(0, Math.min(selectionStart, editorLyrics.length()));
            int end = Math.max(0, Math.min(selectionEnd, editorLyrics.length()));
            if (end < start) {
                int swap = start;
                start = end;
                end = swap;
            }
            String selectedChoPro = editorLyrics.substring(start, end);
            String selectedOpenSong = mainActivityInterface.getConvertChoPro().fromChordProToOpenSong(selectedChoPro);
            String mergedOpenSong = ShortLineMerger.merge(selectedOpenSong, maxLength);
            String mergedChoPro = mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(mergedOpenSong);
            previewEditorLyrics = editorLyrics.substring(0, start) + mergedChoPro + editorLyrics.substring(end);
            previewLyrics = mergedOpenSong;
            boolean changed = !previewEditorLyrics.equals(editorLyrics);
            showPreviewText(changed ? previewEditorLyrics : getString(R.string.merge_short_lines_none));
            myView.applyMerge.setEnabled(changed);
            return;
        }
        if (hasSelection) {
            previewLyrics = ShortLineMerger.merge(sourceLyrics, selectionStart, selectionEnd, maxLength);
        } else {
            previewLyrics = ShortLineMerger.merge(sourceLyrics, maxLength);
        }
        previewEditorLyrics = editingAsChoPro
                ? mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(previewLyrics)
                : previewLyrics;
        boolean changed = previewEditorLyrics != null && !previewEditorLyrics.equals(editorLyrics);
        showPreviewText(changed ? previewEditorLyrics : getString(R.string.merge_short_lines_none));
        myView.applyMerge.setEnabled(changed);
    }

    private int readMaxLength() {
        try {
            String text = myView.maxLength.getText() == null ? "" : myView.maxLength.getText().toString().trim();
            if (text.isEmpty()) {
                return maxLength;
            }
            return ShortLineMerger.clampMaxLength(Integer.parseInt(text));
        } catch (NumberFormatException e) {
            return maxLength;
        }
    }

    private void applyMerge() {
        maxLength = readMaxLength();
        mainActivityInterface.getPreferences().setMyPreferenceInt("mergeShortLinesMaxLength", maxLength);
        refreshPreview();
        if (openingFragment != null && previewEditorLyrics != null && !previewEditorLyrics.equals(editorLyrics)) {
            openingFragment.applyMergedLyrics(previewEditorLyrics);
        }
        dismiss();
    }
}
