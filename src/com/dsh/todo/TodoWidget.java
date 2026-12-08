package com.dsh.todo;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class TodoWidget extends AppWidgetProvider {

    private static final String[] CAT_NAMES = {"每日", "每周", "每月", "季度", "年度", "自定义"};

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, build(context));
    }

    public static void refresh(Context context) {
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(context);
            int[] ids = manager.getAppWidgetIds(new ComponentName(context, TodoWidget.class));
            for (int id : ids) manager.updateAppWidget(id, build(context));
        } catch (Exception ignored) {
        }
    }

    static RemoteViews build(Context context) {
        RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.widget_todo);
        SharedPreferences sp = context.getSharedPreferences("todo", Context.MODE_PRIVATE);

        int urgent = 0, pending = 0;
        String top = "", cat = "", due = "";

        TodoCore.Summary live = TodoCore.compute(sp.getString("data", ""), System.currentTimeMillis());
        if (live != null) {
            urgent = live.urgent;
            pending = live.pending;
            top = live.top;
            cat = live.cat;
            due = live.due;
        } else {
            try {
                JSONObject j = new JSONObject(sp.getString("summary", "{}"));
                urgent = j.optInt("urgent", 0);
                pending = j.optInt("pending", 0);
                top = j.optString("top", "");
                cat = j.optString("cat", "");
                due = j.optString("due", "");
            } catch (Exception ignored) {
            }
        }

        v.setTextViewText(R.id.w_urgent, String.valueOf(urgent));
        v.setTextViewText(R.id.w_pending, String.valueOf(pending));
        if (top.length() == 0) {
            top = "打开应用添加待办";
            cat = "";
            due = "";
        }
        v.setTextViewText(R.id.w_top, top);
        String meta = cat.length() > 0 ? cat + (due.length() > 0 ? " · " + due : "") : "";
        v.setTextViewText(R.id.w_meta, meta);
        v.setViewVisibility(R.id.w_meta, meta.length() > 0 ? View.VISIBLE : View.GONE);

        Intent i = new Intent(context, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, 0, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.w_root, pi);
        return v;
    }

}
