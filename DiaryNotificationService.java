package ru.arduinfo.schoolwidget;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

/** Читает только текст уведомлений явно разрешённого приложения дневника. */
public class DiaryNotificationService extends NotificationListenerService {
    public static final String DIARY_PACKAGE = "ru.mes.dnevnik.fgis";
    public static final String PREF = "diary_notifications";
    public static final String KEY = "items";
    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !DIARY_PACKAGE.equals(sbn.getPackageName())) return;
        Notification n=sbn.getNotification(); if(n==null||n.extras==null)return;
        CharSequence title=n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text=n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if(text==null) text=n.extras.getCharSequence(Notification.EXTRA_TEXT);
        if(text==null){CharSequence[] lines=n.extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);if(lines!=null&&lines.length>0){StringBuilder x=new StringBuilder();for(CharSequence line:lines){if(x.length()>0)x.append('\n');x.append(line);}text=x.toString();}}
        String a=title==null?"Моя школа Дневник":title.toString().trim();
        String b=text==null?"":text.toString().trim(); if(b.isEmpty())return;
        try{
            SharedPreferences prefs=getSharedPreferences(PREF,MODE_PRIVATE);
            JSONArray old=new JSONArray(prefs.getString(KEY,"[]")); JSONArray next=new JSONArray();
            JSONObject item=new JSONObject(); item.put("time",sbn.getPostTime());item.put("title",a);item.put("text",b);next.put(item);
            for(int i=0;i<old.length()&&i<49;i++){JSONObject prev=old.getJSONObject(i);if(!b.equals(prev.optString("text"))||!a.equals(prev.optString("title")))next.put(prev);}
            prefs.edit().putString(KEY,next.toString()).apply();
            DiaryInterpreter.accept(this,a,b,sbn.getPostTime());
            // Виджет обновляется сразу после получения уведомления.
            sendBroadcast(new android.content.Intent(MainActivity.ACTION_DIARY_UPDATED).setPackage(getPackageName()));
        }catch(Exception ignored){}
    }
}
