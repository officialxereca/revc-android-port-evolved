package com.revc.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.RelativeLayout;
import android.widget.TextView;

/** The CHEATS button at the top of the game screen and its list. */
final class CheatMenu {
    private static native int nativeCount();
    private static native String nativeText(int index, int part); // 0 group, 1 name, 2 description
    private static native void nativeRequest(int index);

    static void attach(Activity activity, ViewGroup parent) {
        float d = activity.getResources().getDisplayMetrics().density;
        TextView button = new TextView(activity);
        button.setText("CHEATS");
        button.setTextColor(Color.WHITE);
        button.setTextSize(11);
        button.setPadding((int) (14 * d), (int) (8 * d), (int) (14 * d), (int) (8 * d));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x66000000);
        bg.setStroke((int) d, 0x99FFFFFF);
        bg.setCornerRadius(20 * d);
        button.setBackground(bg);
        button.setOnClickListener(v -> show(activity));
        RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        lp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        lp.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        lp.leftMargin = (int) (170 * d);
        lp.topMargin = (int) (8 * d);
        parent.addView(button, lp);
    }

    private static void show(Activity activity) {
        final int count = nativeCount();
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(activity, android.R.layout.simple_list_item_1, new String[count]) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView view = convertView instanceof TextView ? (TextView) convertView : new TextView(activity);
                String name = nativeText(position, 1);
                SpannableString text = new SpannableString(name + "\n" + nativeText(position, 0) + " - " + nativeText(position, 2));
                text.setSpan(new RelativeSizeSpan(0.75f), name.length(), text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                text.setSpan(new ForegroundColorSpan(0xFFBBBBBB), name.length(), text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                view.setText(text);
                view.setTextColor(Color.WHITE);
                view.setTextSize(16);
                view.setGravity(Gravity.CENTER_VERTICAL);
                view.setPadding(48, 20, 48, 20);
                return view;
            }
        };
        new AlertDialog.Builder(activity, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("CHEATS")
                .setAdapter(adapter, (dialog, which) -> nativeRequest(which))
                .setNegativeButton("Close", null)
                .show();
    }
}
