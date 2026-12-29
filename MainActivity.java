package com.ratul.hisabnote;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 120, 48, 48);

        Button start = new Button(this);
        start.setText("ভাসমান হিসাব চালু করুন");
        start.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "অনুমতি চালু করে ফিরে এসে আবার চাপুন", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
            startForegroundService(new Intent(this, FloatingService.class));
            moveTaskToBack(true);
        });

        Button stop = new Button(this);
        stop.setText("বন্ধ করুন");
        stop.setOnClickListener(v -> stopService(new Intent(this, FloatingService.class)));

        box.addView(start);
        box.addView(stop);
        setContentView(box);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
    }
}
