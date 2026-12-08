package com.dsh.todo;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/** 纯 Java 的待办统计逻辑，供桌面小部件使用（不依赖 Android API）。 */
public class TodoCore {

    private static final String[] CAT_NAMES = {"每日", "每周", "每月", "季度", "年度", "自定义"};

    public static class Summary {
        public int urgent;
        public int pending;
        public String top = "";
        public String cat = "";
        public String due = "";
    }

    public static Summary compute(String data, long now) {
        if (data == null || data.length() == 0) return null;
        try {
            JSONObject root = new JSONObject(data);
            JSONArray items = root.optJSONArray("items");
            if (items == null) return null;
            Summary s = new Summary();
            countAll(items, now, s);

            JSONObject best = null;
            long bestDue = Long.MAX_VALUE;
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it == null || "done".equals(it.optString("status"))) continue;
                long due = dueOf(it, now);
                boolean pin = it.optBoolean("pinned", false);
                boolean bestPin = best != null && best.optBoolean("pinned", false);
                if (best == null || (pin && !bestPin) || (pin == bestPin && due < bestDue)) {
                    best = it;
                    bestDue = due;
                }
            }
            if (best != null) {
                s.top = best.optString("title", "");
                s.cat = catName(best.optString("type", "daily"));
                s.due = dueLabel(bestDue, now);
            }
            return s;
        } catch (Exception e) {
            return null;
        }
    }

    static void countAll(JSONArray items, long now, Summary s) {
        for (int i = 0; i < items.length(); i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            if (!"done".equals(it.optString("status"))) {
                s.pending++;
                if (level(it, now) == 2) s.urgent++;
            }
            JSONArray kids = it.optJSONArray("children");
            if (kids != null) countAll(kids, now, s);
        }
    }

    static String catName(String type) {
        if ("weekly".equals(type)) return CAT_NAMES[1];
        if ("monthly".equals(type)) return CAT_NAMES[2];
        if ("quarterly".equals(type)) return CAT_NAMES[3];
        if ("yearly".equals(type)) return CAT_NAMES[4];
        if ("custom".equals(type)) return CAT_NAMES[5];
        return CAT_NAMES[0];
    }

    static Calendar cal(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return c;
    }

    public static long dueOf(JSONObject it, long now) {
        String type = it.optString("type", "daily");
        Calendar c = cal(now);
        if ("custom".equals(type)) {
            long end = it.optLong("end", 0);
            return end > 0 ? end : Long.MAX_VALUE;
        }
        if ("daily".equals(type)) {
            return endOfDay(c);
        }
        if ("weekly".equals(type)) {
            int dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            c.add(Calendar.DAY_OF_MONTH, 6 - dow);
            return endOfDay(c);
        }
        if ("monthly".equals(type)) {
            c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
            return endOfDay(c);
        }
        if ("quarterly".equals(type)) {
            int q = c.get(Calendar.MONTH) / 3;
            c.set(Calendar.MONTH, q * 3 + 2);
            c.set(Calendar.DAY_OF_MONTH, c.getActualMaximum(Calendar.DAY_OF_MONTH));
            return endOfDay(c);
        }
        c.set(Calendar.MONTH, Calendar.DECEMBER);
        c.set(Calendar.DAY_OF_MONTH, 31);
        return endOfDay(c);
    }

    static long endOfDay(Calendar c) {
        c.set(Calendar.HOUR_OF_DAY, 23);
        c.set(Calendar.MINUTE, 59);
        c.set(Calendar.SECOND, 59);
        c.set(Calendar.MILLISECOND, 999);
        return c.getTimeInMillis();
    }

    /** 0=绿 1=黄 2=红 */
    public static int level(JSONObject it, long now) {
        String type = it.optString("type", "daily");
        Calendar c = cal(now);
        if ("daily".equals(type)) {
            int h = c.get(Calendar.HOUR_OF_DAY);
            if (h < 12) return 0;
            if (h < 16) return 1;
            return 2;
        }
        if ("weekly".equals(type)) {
            int dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            if (dow <= 2) return 0;
            if (dow == 3) return 1;
            return 2;
        }
        if ("monthly".equals(type)) {
            int day = c.get(Calendar.DAY_OF_MONTH);
            int days = c.getActualMaximum(Calendar.DAY_OF_MONTH);
            if (day <= 10) return 0;
            if (day > days - 10) return 2;
            return 1;
        }
        if ("quarterly".equals(type)) {
            int qm = c.get(Calendar.MONTH) % 3;
            if (qm == 0) return 0;
            if (qm == 1) return 1;
            return 2;
        }
        if ("yearly".equals(type)) {
            int mm = c.get(Calendar.MONTH) + 1;
            if (mm <= 4) return 0;
            if (mm <= 8) return 1;
            return 2;
        }
        long end = it.optLong("end", 0);
        if (end <= 0) return 1;
        long start = it.optLong("start", 0);
        if (start > 0 && now < start) return 0;
        long base = start > 0 ? start : end - 86400000L;
        double p = (now - base) / (double) Math.max(1, end - base);
        if (p < 1.0 / 3) return 0;
        if (p < 2.0 / 3) return 1;
        return 2;
    }

    static String dueLabel(long due, long now) {
        if (due == Long.MAX_VALUE) return "";
        Calendar a = cal(now);
        Calendar b = cal(due);
        clearTime(a);
        clearTime(b);
        long diff = Math.round((b.getTimeInMillis() - a.getTimeInMillis()) / 86400000.0);
        String day;
        if (diff == 0) day = "今天";
        else if (diff == 1) day = "明天";
        else if (diff == 2) day = "后天";
        else day = String.format(Locale.CHINA, "%02d/%02d", b.get(Calendar.MONTH) + 1, b.get(Calendar.DAY_OF_MONTH));
        Calendar d = cal(due);
        return "截止 " + day + " " + String.format(Locale.CHINA, "%02d:%02d",
                d.get(Calendar.HOUR_OF_DAY), d.get(Calendar.MINUTE));
    }

    static void clearTime(Calendar c) {
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
    }
}
