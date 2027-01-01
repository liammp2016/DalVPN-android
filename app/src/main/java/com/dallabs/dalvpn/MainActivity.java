package com.dallabs.dalvpn;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(26), dp(54), dp(26), dp(28));
        root.setBackgroundColor(Color.rgb(9, 12, 22));

        TextView brand = text("DALVPN", 15, Color.rgb(160, 135, 255), true);
        brand.setLetterSpacing(0.22f);
        root.addView(brand);

        TextView title = text("Your connection.\nYour control.", 30, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = dp(42);
        root.addView(title, titleParams);

        TextView status = text("NOT CONFIGURED", 12, Color.rgb(255, 190, 90), true);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(16), dp(10), dp(16), dp(10));
        status.setBackgroundColor(Color.rgb(38, 31, 24));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.topMargin = dp(34);
        root.addView(status, statusParams);

        TextView info = text(
                "DalVPN has been installed, but it is not connected to a VPN server yet. "
                + "A supported server address and protocol configuration are required before "
                + "a secure VPN connection can be enabled.",
                15, Color.rgb(185, 192, 207), false);
        info.setGravity(Gravity.CENTER);
        info.setLineSpacing(dp(5), 1.0f);
        LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        infoParams.topMargin = dp(28);
        root.addView(info, infoParams);

        TextView footer = text("DAL LABS  •  VERSION 1.0.0", 11,
                Color.rgb(105, 115, 137), true);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(54);
        root.addView(footer, footerParams);

        setContentView(root);
    }
}
