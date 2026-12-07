package ru.arduinfo.schoolwidget;

import android.appwidget.*;
import android.content.*;
import android.widget.RemoteViews;

public class TodayWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){for(int id:ids) render(c,m,id);}
    public static void update(Context c){AppWidgetManager m=AppWidgetManager.getInstance(c);ComponentName n=new ComponentName(c,TodayWidget.class);int[] ids=m.getAppWidgetIds(n);for(int id:ids)render(c,m,id);}
    static void render(Context c,AppWidgetManager m,int id){
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_today);
        int day=Schedule.day();v.setTextViewText(R.id.widgetTitle,Schedule.DAYS[day].toUpperCase()+"   "+Schedule.date());
        StringBuilder b=new StringBuilder();String[] bells=Schedule.bells(day);boolean any=false;
        for(int i=0;i<bells.length;i++){String s=Schedule.subject(c,day,i),g=Schedule.grade(c,day,i),h=Schedule.homework(c,day,i);if(s.isEmpty())continue;any=true;b.append(i+1).append(". ").append(s);if(!g.isEmpty())b.append("     ").append(g);String room=Schedule.room(c,day,i);if(!room.isEmpty())b.append(" · каб. ").append(room);b.append("   ").append(bells[i]).append('\n');if(!h.isEmpty())b.append("   ДЗ: ").append(h).append('\n');b.append('\n');}
        if(!any)b.append("Открой приложение и добавь уроки на сегодня.");
        v.setTextViewText(R.id.widgetBody,b.toString().trim());Intent open=new Intent(c,MainActivity.class);PendingIntent pi=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);v.setOnClickPendingIntent(R.id.widgetRoot,pi);m.updateAppWidget(id,v);
    }
}
