package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.BottomSheetCommon;
import com.garethevans.church.opensongtablet.databinding.BottomSheetMergeShortLinesBinding;
import com.garethevans.church.opensongtablet.interfaces.MainActivityInterface;

import java.util.HashMap;
import java.util.Map;

public class MergeShortLinesBottomSheet extends BottomSheetCommon {

    private BottomSheetMergeShortLinesBinding myView;
    private MainActivityInterface mainActivityInterface;
    private final EditSongFragmentLyrics openingFragment;
    private String editorLyrics = "";
    private String sourceLyrics = "";
    private String choProPrefix = "";
    private String choProSuffix = "";
    private int selectionStart;
    private int selectionEnd;
    private boolean hasSelection;
    private boolean editingAsChoPro;
    private boolean choProSelection;
    private String previewEditorLyrics = "";
    private int maxLength = ShortLineMerger.DEFAULT_MAX_LENGTH;
    private final Map<Integer, Integer> overrides = new HashMap<>();
    private Typeface mono = Typeface.MONOSPACE;
    private boolean updatingLengthField;
    private boolean resetScrollOnNextRender = true;
    private int restoreBoundary = -1;
    private int restoreOffset;
    private int restoreScrollX;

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
            if (editingAsChoPro && hasSelection) {
                int start = Math.max(0, Math.min(selectionStart, editorLyrics.length()));
                int end = Math.max(0, Math.min(selectionEnd, editorLyrics.length()));
                if (end < start) {
                    int swap = start;
                    start = end;
                    end = swap;
                }
                choProSelection = true;
                choProPrefix = editorLyrics.substring(0, start);
                choProSuffix = editorLyrics.substring(end);
                sourceLyrics = mainActivityInterface.getConvertChoPro()
                        .fromChordProToOpenSong(editorLyrics.substring(start, end));
            } else if (editingAsChoPro) {
                sourceLyrics = mainActivityInterface.getConvertChoPro().fromChordProToOpenSong(editorLyrics);
            } else {
                sourceLyrics = editorLyrics;
            }
        }

        maxLength = ShortLineMerger.clampMaxLength(mainActivityInterface.getPreferences()
                .getMyPreferenceInt("mergeShortLinesMaxLength", ShortLineMerger.DEFAULT_MAX_LENGTH));
        updatingLengthField = true;
        myView.maxLength.setText(String.valueOf(maxLength));
        updatingLengthField = false;
        myView.scopeInfo.setText(getString(hasSelection
                ? R.string.merge_short_lines_scope_selection
                : R.string.merge_short_lines_scope_all));
        if (mainActivityInterface.getMyFonts() != null
                && mainActivityInterface.getMyFonts().getMonoFont() != null) {
            mono = mainActivityInterface.getMyFonts().getMonoFont();
        }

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
                if (!updatingLengthField) {
                    resetScrollOnNextRender = true;
                    refreshPreview();
                }
            }
        });
        myView.cancelMerge.setOnClickListener(v -> dismiss());
        myView.applyMerge.setOnClickListener(v -> applyMerge());

        return myView.getRoot();
    }

    private void refreshPreview() {
        maxLength = readMaxLength();
        Map<Integer, Integer> kept = ShortLineMerger.keepValidOverrides(
                sourceLyrics, planStart(), planEnd(), maxLength, overrides);
        overrides.clear();
        overrides.putAll(kept);

        ShortLineMerger.SongPlan songPlan = ShortLineMerger.plan(
                sourceLyrics, planStart(), planEnd(), maxLength, overrides);
        String mergedOpenSong = songPlan.mergedLyrics;
        if (choProSelection) {
            String mergedChoPro = mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(mergedOpenSong);
            previewEditorLyrics = choProPrefix + mergedChoPro + choProSuffix;
        } else if (editingAsChoPro) {
            previewEditorLyrics = mainActivityInterface.getConvertChoPro().fromOpenSongToChordPro(mergedOpenSong);
        } else {
            previewEditorLyrics = mergedOpenSong;
        }
        renderPreview(songPlan);
        boolean changed = previewEditorLyrics != null && !previewEditorLyrics.equals(editorLyrics);
        myView.applyMerge.setEnabled(changed);
        restorePreviewScroll();
    }

    private void restorePreviewScroll() {
        if (myView == null) {
            return;
        }
        final boolean reset = resetScrollOnNextRender;
        final int boundary = restoreBoundary;
        final int offset = restoreOffset;
        final int scrollX = restoreScrollX;
        resetScrollOnNextRender = false;
        myView.previewRows.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        if (myView == null) {
                            return;
                        }
                        myView.previewRows.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        if (reset || boundary < 0) {
                            myView.previewHorizontalScroll.scrollTo(0, 0);
                            myView.previewVerticalScroll.scrollTo(0, 0);
                            return;
                        }
                        myView.previewHorizontalScroll.scrollTo(scrollX, 0);
                        View toggle = myView.previewRows.findViewWithTag("mergePreviewToggle:" + boundary);
                        if (toggle != null) {
                            int target = toggle.getTop() - offset;
                            myView.previewVerticalScroll.scrollTo(0, Math.max(0, target));
                        }
                    }
                });
    }

    private int planStart() {
        return hasSelection && !choProSelection ? selectionStart : 0;
    }

    private int planEnd() {
        return hasSelection && !choProSelection ? selectionEnd : 0;
    }

    private void renderPreview(ShortLineMerger.SongPlan songPlan) {
        if (getContext() == null) {
            return;
        }
        MergeShortLinesPreview.populate(requireContext(), myView.previewRows, songPlan, mono, boundary -> {
            rememberTogglePosition(boundary.afterUnit);
            if (boundary.joined) {
                overrides.put(boundary.afterUnit, ShortLineMerger.OVERRIDE_FORCE_SPLIT);
            } else if (ShortLineMerger.joinReason(songPlan, boundary.afterUnit) == ShortLineMerger.JOIN_AVAILABLE) {
                overrides.put(boundary.afterUnit, ShortLineMerger.OVERRIDE_FORCE_JOIN);
            }
            refreshPreview();
        });
    }

    private void rememberTogglePosition(int boundary) {
        resetScrollOnNextRender = false;
        restoreBoundary = boundary;
        restoreScrollX = myView.previewHorizontalScroll.getScrollX();
        View toggle = myView.previewRows.findViewWithTag("mergePreviewToggle:" + boundary);
        if (toggle != null) {
            restoreOffset = toggle.getTop() - myView.previewVerticalScroll.getScrollY();
        } else {
            restoreOffset = 0;
        }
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
