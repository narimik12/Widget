package ru.arduinfo.schoolwidget;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public final class Schedule {
    public static final String PREF="school_schedule";
    public static final String[] DAYS={"Воскресенье","Понедельник","Вторник","Среда","Четверг","Пятница","Суббота"};
    private static final String[][] BELLS={
        {},
        {"08:00–08:30","08:45–09:25","09:40–10:20","10:35–11:15","11:30–12:10","12:20–13:00","13:10–13:50","14:00–14:40"},
        {"08:00–08:45","09:00–09:45","10:00–10:45","11:00–11:45","12:00–12:45","12:55–13:40","13:50–14:35"},
        {"08:00–08:45","09:00–09:45","10:00–10:45","11:00–11:45","12:00–12:45","12:55–13:40","13:50–14:35"},
        {"08:00–08:30","08:45–09:25","09:40–10:20","10:35–11:15","11:30–12:10","12:20–13:00","13:10–13:50","14:00–14:40"},
        {"08:00–08:45","09:00–09:45","10:00–10:45","11:00–11:45","12:00–12:45","12:55–13:40","13:50–14:35"},
        {"08:00–08:40","08:50–09:30","09:40–10:20","10:30–11:10","11:15–11:55","12:00–12:40"}
    };
    public static int day(){ return Calendar.getInstance().get(Calendar.DAY_OF_WEEK)-1; }
    public static String date(){ return new SimpleDateFormat("d MMMM",new Locale("ru")).format(Calendar.getInstance().getTime()); }
    public static String[] bells(int day){ return BELLS[day]; }
    public static String subject(Context c,int day,int lesson){ return prefs(c).getString("s_"+day+"_"+lesson,""); }
    public static String grade(Context c,int day,int lesson){ return prefs(c).getString("g_"+day+"_"+lesson,""); }
    public static String homework(Context c,int day,int lesson){ return prefs(c).getString("h_"+day+"_"+lesson,""); }
    public static String room(Context c,int day,int lesson){ return prefs(c).getString("room_"+day+"_"+lesson,""); }

    /** Полное сохранение урока (предмет, кабинет, оценка, ДЗ). */
    public static void save(Context c,int day,int lesson,String s,String room,String g,String h){
        prefs(c).edit()
            .putString("s_"+day+"_"+lesson,s.trim())
            .putString("room_"+day+"_"+lesson,room.trim())
            .putString("g_"+day+"_"+lesson,g.trim())
            .putString("h_"+day+"_"+lesson,h.trim())
            .apply();
    }

    /** Сохранение без изменения кабинета. */
    public static void save(Context c,int day,int lesson,String s,String g,String h){
        save(c,day,lesson,s,room(c,day,lesson),g,h);
    }

    /**
     * Запись результата распознавания на выбранный день.
     * Предмет и кабинет заменяются. Оценка и ДЗ сохраняются, только если предмет урока не изменился:
     * иначе они относились бы к другому уроку и очищаются, чтобы не попасть в чужой предмет.
     */
    public static void importDay(Context c,int day,java.util.List<String[]> rows){
        SharedPreferences p=prefs(c);
        SharedPreferences.Editor e=p.edit();
        for(int i=0;i<bells(day).length;i++){
            String[] row=(rows!=null&&i<rows.size()&&rows.get(i)!=null)?rows.get(i):new String[]{"",""};
            String newSubject=norm(row[0]);
            String newRoom=row.length>1&&row[1]!=null?row[1].trim():"";
            String oldSubject=norm(p.getString("s_"+day+"_"+i,""));
            e.putString("s_"+day+"_"+i,newSubject).putString("room_"+day+"_"+i,newRoom);
            if(!oldSubject.isEmpty()&&!oldSubject.equalsIgnoreCase(newSubject)){
                e.putString("g_"+day+"_"+i,"").putString("h_"+day+"_"+i,"");
            }
        }
        e.apply();
    }

    private static String norm(String s){ return s==null?"":s.replaceAll("\\s+"," ").trim(); }

    private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
}
