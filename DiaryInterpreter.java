package ru.arduinfo.schoolwidget;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.*;

/** Безопасный локальный разбор уведомлений. Не выдумывает оценку/ДЗ, если формат неоднозначен. */
public final class DiaryInterpreter {
    public static final String REVIEW_PREF="diary_review";
    public static void accept(Context c,String title,String text,long time){
        String all=(title==null?"":title)+"\\n"+(text==null?"":text);String low=all.toLowerCase(new Locale("ru"));
        String type="other",subject="",value="",date="";int grade=-1;
        if(low.matches("(?s).*(домашн.*задан|дз на|задание на завтра|выполнить).*")){type="homework";value=text==null?"":text;}
        Matcher gm=Pattern.compile("(?iu)(?:оценк[аи]?|выставил[аи]?|получен[ао]? оценк[аи]?|балл)\\D{0,25}([2-5])(?:\\s|$|[.,!])").matcher(all);
        if(gm.find()){type="grade";grade=Integer.parseInt(gm.group(1));value=gm.group(1);}
        Matcher dm=Pattern.compile("(?<!\\d)([0-3]?\\d)[.](0?[1-9]|1[0-2])(?:[.]20\\d\\d)?").matcher(all);if(dm.find())date=dm.group();
        // Извлекаем вероятное название предмета из текста, но не подставляем его без проверки.
        String[] subjects={"математика","алгебра","геометрия","русский язык","рус яз","литература","история","английский язык","англ яз","биология","география","физика","химия","информатика","обществознание","татарский язык","тат яз"};
        for(String s:subjects)if(low.contains(s)){subject=s;break;}
        // Сохраняем исходный текст и результат интерпретации для экрана проверки.
        try{SharedPreferences p=c.getSharedPreferences(REVIEW_PREF,Context.MODE_PRIVATE);JSONArray old=new JSONArray(p.getString("items","[]")),next=new JSONArray();JSONObject o=new JSONObject();o.put("time",time);o.put("title",title==null?"":title);o.put("text",text==null?"":text);o.put("type",type);o.put("subject",subject);o.put("value",value);o.put("grade",grade);o.put("date",date);next.put(o);for(int i=0;i<old.length()&&i<99;i++)next.put(old.getJSONObject(i));p.edit().putString("items",next.toString()).apply();}catch(Exception ignored){}
        // Автозапись оценки: только если предмет однозначно совпадает ровно с одним уроком сегодняшнего дня
        // и дата уведомления (если указана) — сегодняшняя. Иначе событие остаётся только в списке проверки.
        if("grade".equals(type)&&!subject.isEmpty()&&isTodayOrUnspecified(date)){
            int d=Schedule.day();
            int matchIndex=-1, matches=0;
            for(int i=0;i<Schedule.bells(d).length;i++){
                String saved=Schedule.subject(c,d,i).toLowerCase(new Locale("ru")).trim();
                if(saved.isEmpty())continue;
                if(saved.contains(subject)||subject.contains(saved)){matches++;matchIndex=i;}
            }
            if(matches==1){
                Schedule.save(c,d,matchIndex,Schedule.subject(c,d,matchIndex),Schedule.room(c,d,matchIndex),
                    String.valueOf(grade),Schedule.homework(c,d,matchIndex));
            }
        }
        TodayWidget.update(c);
    }

    /** Дата из уведомления совпадает с сегодняшним днём и месяцем, либо даты нет. */
    static boolean isTodayOrUnspecified(String date){
        if(date==null||date.isEmpty())return true;
        Matcher m=Pattern.compile("([0-3]?\\d)[.](0?[1-9]|1[0-2])").matcher(date);
        if(!m.find())return false;
        java.util.Calendar now=java.util.Calendar.getInstance();
        int day=Integer.parseInt(m.group(1));
        int month=Integer.parseInt(m.group(2));
        return day==now.get(java.util.Calendar.DAY_OF_MONTH)&&month==now.get(java.util.Calendar.MONTH)+1;
    }
}
