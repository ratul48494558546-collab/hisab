package com.ratul.hisabnote;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.IBinder;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class FloatingService extends Service {
    private WindowManager wm;
    private TextView bubble;
    private View panel;
    private WindowManager.LayoutParams bubbleLp;
    private SharedPreferences prefs;
    private TextView total, list;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationChannel ch = new NotificationChannel("f", "ভাসমান হিসাব",
                NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        startForeground(1, new Notification.Builder(this, "f")
                .setContentTitle("ভাসমান হিসাব চালু আছে")
                .setSmallIcon(android.R.drawable.ic_menu_edit).build());
        prefs = getSharedPreferences("hisab", MODE_PRIVATE);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        showBubble();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private WindowManager.LayoutParams params(int w, int h, int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        return p;
    }

    private void showBubble() {
        bubble = new TextView(this);
        bubble.setText("৳");
        bubble.setTextSize(26);
        bubble.setTextColor(Color.WHITE);
        bubble.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(Color.rgb(25, 118, 210));
        bubble.setBackground(bg);
        bubbleLp = params(dp(56), dp(56), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        bubbleLp.x = dp(8);
        bubbleLp.y = dp(200);
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved;
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY();
                        startX = bubbleLp.x; startY = bubbleLp.y;
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) moved = true;
                        if (moved) {
                            bubbleLp.x = startX + (int) dx;
                            bubbleLp.y = startY + (int) dy;
                            wm.updateViewLayout(bubble, bubbleLp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) togglePanel();
                        return true;
                }
                return false;
            }
        });
        wm.addView(bubble, bubbleLp);
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        return e;
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(l);
        return b;
    }

    private void togglePanel() {
        if (panel != null) { closePanel(); return; }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(12), dp(12), dp(12));
        box.setBackgroundColor(Color.WHITE);

        total = new TextView(this);
        total.setTextSize(18);
        total.setTextColor(Color.BLACK);
        EditText what = field("কিসের হিসাব");
        EditText amount = field("টাকা");
        amount.setKeyListener(DigitsKeyListener.getInstance("0123456789.০১২৩৪৫৬৭৮৯"));

        LinearLayout row = new LinearLayout(this);
        row.addView(button("+ আয়", v -> add(what, amount, 1)));
        row.addView(button("- খরচ", v -> add(what, amount, -1)));
        row.addView(button("✕", v -> closePanel()));

        list = new TextView(this);
        list.setTextColor(Color.DKGRAY);
        EditText note = field("নোট লিখুন");
        note.setText(prefs.getString("note", ""));
        note.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                prefs.edit().putString("note", s.toString()).apply();
            }
        });

        box.addView(total);
        box.addView(what);
        box.addView(amount);
        box.addView(row);
        box.addView(note);
        box.addView(list);
        box.addView(button("শেষ হিসাবটা মুছুন", v -> removeLast()));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        WindowManager.LayoutParams p = params(dp(300), dp(420), 0);
        p.gravity = Gravity.CENTER;
        p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        panel = scroll;
        wm.addView(panel, p);
        refresh();
    }

    private JSONArray items() {
        try { return new JSONArray(prefs.getString("items", "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }

    private void add(EditText what, EditText amount, int sign) {
        StringBuilder s = new StringBuilder();
        for (char c : amount.getText().toString().toCharArray()) {
            s.append(c >= '০' && c <= '৯' ? (char) ('0' + (c - '০')) : c);
        }
        try {
            double value = Double.parseDouble(s.toString());
            JSONArray a = items();
            a.put(new JSONObject().put("t", what.getText().toString()).put("a", value * sign));
            prefs.edit().putString("items", a.toString()).apply();
            what.setText("");
            amount.setText("");
            refresh();
        } catch (NumberFormatException | JSONException e) {
            Toast.makeText(this, "টাকার পরিমাণ ঠিক করে লিখুন", Toast.LENGTH_SHORT).show();
        }
    }

    private void removeLast() {
        JSONArray a = items();
        if (a.length() == 0) return;
        a.remove(a.length() - 1);
        prefs.edit().putString("items", a.toString()).apply();
        refresh();
    }

    private void refresh() {
        JSONArray a = items();
        double income = 0, cost = 0;
        StringBuilder s = new StringBuilder();
        for (int i = a.length() - 1; i >= 0; i--) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            double v = o.optDouble("a");
            if (v > 0) income += v; else cost -= v;
            s.append(o.optString("t")).append("  ").append(String.format("%+.2f", v)).append('\n');
        }
        total.setText(String.format("আয়: %.2f  খরচ: %.2f\nবাকি: %.2f", income, cost, income - cost));
        list.setText(s.toString());
    }

    private void closePanel() {
        if (panel != null) { wm.removeView(panel); panel = null; }
    }

    @Override
    public void onDestroy() {
        closePanel();
        if (bubble != null) wm.removeView(bubble);
        super.onDestroy();
    }
}
