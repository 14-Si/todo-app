package com.dsh.todo;

import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

public class TodoCoreTest {
    static int pass = 0, fail = 0;
    static TimeZone TZ = TimeZone.getTimeZone("Asia/Shanghai");

    static long t(String s) throws Exception {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        f.setTimeZone(TZ);
        return f.parse(s).getTime();
    }
    static JSONObject item(String type, String status, long start, long end) throws Exception {
        JSONObject o = new JSONObject();
        o.put("type", type); o.put("status", status);
        if (start > 0) o.put("start", start);
        if (end > 0) o.put("end", end);
        return o;
    }
    static void eq(String name, Object got, Object want) {
        if (String.valueOf(got).equals(String.valueOf(want))) pass++;
        else { fail++; System.out.println("FAIL " + name + " got=" + got + " want=" + want); }
    }

    public static void main(String[] a) throws Exception {
        TimeZone.setDefault(TZ);
        long now = t("2026-12-08 10:00"); // 周二

        eq("daily 10", TodoCore.level(item("daily","todo",0,0), now), 0);
        eq("daily 13", TodoCore.level(item("daily","todo",0,0), t("2026-12-08 13:00")), 1);
        eq("daily 17", TodoCore.level(item("daily","todo",0,0), t("2026-12-08 17:00")), 2);
        eq("weekly 周二", TodoCore.level(item("weekly","todo",0,0), now), 0);
        eq("weekly 周四", TodoCore.level(item("weekly","todo",0,0), t("2026-12-10 10:00")), 1);
        eq("weekly 周五", TodoCore.level(item("weekly","todo",0,0), t("2026-12-11 10:00")), 2);
        eq("monthly 5", TodoCore.level(item("monthly","todo",0,0), t("2026-12-05 10:00")), 0);
        eq("monthly 15", TodoCore.level(item("monthly","todo",0,0), t("2026-12-15 10:00")), 1);
        eq("monthly 25", TodoCore.level(item("monthly","todo",0,0), t("2026-12-25 10:00")), 2);
        eq("quarter 1月", TodoCore.level(item("quarterly","todo",0,0), t("2026-01-05 10:00")), 0);
        eq("quarter 2月", TodoCore.level(item("quarterly","todo",0,0), t("2026-02-05 10:00")), 1);
        eq("quarter 3月", TodoCore.level(item("quarterly","todo",0,0), t("2026-03-05 10:00")), 2);
        eq("year 3月", TodoCore.level(item("yearly","todo",0,0), t("2026-03-05 10:00")), 0);
        eq("year 6月", TodoCore.level(item("yearly","todo",0,0), t("2026-06-05 10:00")), 1);
        eq("year 10月", TodoCore.level(item("yearly","todo",0,0), t("2026-10-05 10:00")), 2);

        long s0 = t("2026-12-01 10:00"), e0 = t("2026-12-11 10:00");
        eq("custom green", TodoCore.level(item("custom","todo",s0,e0), t("2026-12-02 10:00")), 0);
        eq("custom yellow", TodoCore.level(item("custom","todo",s0,e0), t("2026-12-05 10:00")), 1);
        eq("custom red", TodoCore.level(item("custom","todo",s0,e0), t("2026-12-09 10:00")), 2);
        eq("custom expired", TodoCore.level(item("custom","todo",s0,e0), t("2026-12-20 10:00")), 2);

        JSONObject daily = item("daily","todo",0,0);
        eq("due daily", TodoCore.dueOf(daily, now), t("2026-12-08 23:59") + 59999L);
        eq("due weekly", TodoCore.dueOf(item("weekly","todo",0,0), now), t("2026-12-13 23:59") + 59999L);
        eq("due monthly", TodoCore.dueOf(item("monthly","todo",0,0), now), t("2026-12-31 23:59") + 59999L);

        // compute: 逾期自定义 + 每日 + 子项
        JSONObject root = new JSONObject();
        org.json.JSONArray items = new org.json.JSONArray();
        JSONObject overdue = item("custom","todo", t("2026-11-01 10:00"), t("2026-12-01 10:00"));
        overdue.put("title", "逾期任务"); overdue.put("children", new org.json.JSONArray());
        JSONObject daily2 = item("daily","todo",0,0);
        daily2.put("title", "每日任务"); daily2.put("children", new org.json.JSONArray());
        JSONObject done = item("daily","done",0,0);
        done.put("title", "已完成"); done.put("children", new org.json.JSONArray());
        org.json.JSONArray kids = new org.json.JSONArray();
        JSONObject kid = item("daily","todo",0,0); kid.put("title","子任务"); kid.put("children", new org.json.JSONArray());
        kids.put(kid);
        daily2.put("children", kids);
        items.put(overdue); items.put(daily2); items.put(done);
        root.put("items", items);

        TodoCore.Summary s = TodoCore.compute(root.toString(), now);
        eq("pending 含子项", s.pending, 3);
        eq("urgent 含逾期", s.urgent, 1);
        eq("top 为逾期任务", s.top, "逾期任务");
        eq("top 分类", s.cat, "自定义");
        eq("top 截止", s.due, "截止 12/01 10:00");

        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
