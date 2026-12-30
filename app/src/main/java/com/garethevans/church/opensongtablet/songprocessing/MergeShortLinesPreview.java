package com.garethevans.church.opensongtablet.songprocessing;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.garethevans.church.opensongtablet.R;
import com.garethevans.church.opensongtablet.customviews.MyMaterialSimpleTextView;

/**
 * Builds the merge preview rows: left-aligned monospace lines and a toggle
 * between every pair of mergeable units.
 */
final class MergeShortLinesPreview {

    interface ToggleListener {
        void onToggle(ShortLineMerger.Boundary boundary);
    }

    private MergeShortLinesPreview() {}

    private static ShortLineMerger.SongPlan currentPlan;

    static void populate(Context context, LinearLayout rows, ShortLineMerger.SongPlan plan,
                         Typeface mono, ToggleListener listener) {
        currentPlan = plan;
        rows.removeAllViews();
        rows.setGravity(Gravity.START);
        rows.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        if (plan == null || plan.items.isEmpty()) {
            rows.addView(lineView(context, context.getString(R.string.merge_short_lines_none), mono));
            return;
        }
        int widest = 0;
        for (int i = 0; i < plan.items.size(); i++) {
            ShortLineMerger.PreviewItem item = plan.items.get(i);
            MyMaterialSimpleTextView line = lineView(context, item.text, mono);
            widest = Math.max(widest, line.getMinWidth());
            rows.addView(line);
            if (item.raw) {
                continue;
            }
            // A group of three or more shows one split toggle per internal boundary.
            for (int b = item.unitIndex; b < item.unitIndex + item.unitCount - 1; b++) {
                ShortLineMerger.Boundary boundary = plan.boundaryAfter(b);
                if (boundary != null) {
                    rows.addView(toggleView(context, boundary, listener));
                }
            }
            ShortLineMerger.Boundary after = plan.boundaryAfter(item.unitIndex + item.unitCount - 1);
            if (after != null && !after.joined) {
                rows.addView(toggleView(context, after, listener));
            }
        }
        rows.setMinimumWidth(widest);
    }

    static MyMaterialSimpleTextView lineView(Context context, String text, Typeface mono) {
        MyMaterialSimpleTextView view = new MyMaterialSimpleTextView(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.START;
        view.setLayoutParams(params);
        view.setGravity(Gravity.START);
        view.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        view.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        view.setHorizontallyScrolling(true);
        view.setSingleLine(false);
        view.setTypeface(mono == null ? Typeface.MONOSPACE : mono);
        view.setText(text == null ? "" : text);
        view.setMinWidth(measureTextWidth(view, view.getText().toString()));
        view.setTag("mergePreviewLine");
        return view;
    }

    static int measureTextWidth(MyMaterialSimpleTextView view, String text) {
        int widest = 0;
        String[] lines = text.split("\n", -1);
        for (String line : lines) {
            widest = Math.max(widest, (int) Math.ceil(view.getPaint().measureText(line)));
        }
        return widest + view.getPaddingLeft() + view.getPaddingRight() + 8;
    }

    static MyMaterialSimpleTextView toggleView(Context context, final ShortLineMerger.Boundary boundary,
                                               final ToggleListener listener) {
        MyMaterialSimpleTextView chip = new MyMaterialSimpleTextView(context);
        int minHeight = (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 40, context.getResources().getDisplayMetrics());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.START;
        params.topMargin = 4;
        params.bottomMargin = 4;
        chip.setLayoutParams(params);
        chip.setMinHeight(minHeight);
        chip.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        chip.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        chip.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        chip.setPadding(24, 12, 24, 12);
        chip.setClickable(true);
        chip.setFocusable(true);
        TypedValue ripple = new TypedValue();
        if (context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)) {
            chip.setBackgroundResource(ripple.resourceId);
        }
        int reason = boundary.joined
                ? ShortLineMerger.JOIN_AVAILABLE
                : ShortLineMerger.joinReason(currentPlan, boundary.afterUnit);
        boolean canToggle = boundary.joined || reason == ShortLineMerger.JOIN_AVAILABLE;
        String label;
        if (boundary.joined) {
            label = context.getString(R.string.merge_short_lines_joined);
        } else if (reason == ShortLineMerger.JOIN_TOO_LONG) {
            label = context.getString(R.string.merge_short_lines_join_too_long);
        } else {
            label = context.getString(R.string.merge_short_lines_split);
        }
        chip.setText(label);
        chip.setContentDescription(label);
        chip.setTag("mergePreviewToggle:" + boundary.afterUnit);
        chip.setEnabled(canToggle);
        chip.setClickable(canToggle);
        chip.setAlpha(canToggle ? 1f : 0.38f);
        if (!canToggle) {
            chip.setBackground(null);
        }
        chip.setOnClickListener(canToggle ? v -> {
            if (listener != null) {
                listener.onToggle(boundary);
            }
        } : null);
        return chip;
    }
}
