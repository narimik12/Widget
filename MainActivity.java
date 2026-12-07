package ru.arduinfo.schoolwidget;

import android.app.*;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;

public class MainActivity extends Activity {
    public static final String ACTION_DIARY_UPDATED="ru.arduinfo.schoolwidget.DIARY_UPDATED";
    LinearLayout list;
    @Override public void onCreate(Bundle b){super.onCreate(b); getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);}
    @Override protected void onResume(){super.onResume(); render();}
    void render(){
        ScrollView scroll=new ScrollView(this); scroll.setBackgroundColor(Color.BLACK);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(20,22,20,20);scroll.addView(root);
        TextView title=new TextView(this);title.setText("РАСПИСАНИЕ 6А");title.setTextColor(Color.WHITE);title.setTextSize(22);title.setTypeface(null,Typeface.BOLD);root.addView(title);
        TextView date=new TextView(this);date.setText(Schedule.DAYS[Schedule.day()].toUpperCase()+"     "+Schedule.date());date.setTextColor(0xffaaaaaa);date.setTextSize(13);date.setPadding(0,8,0,18);root.addView(date);
        list=new LinearLayout(this);list.setOrientation(1);root.addView(list);
        String[] bells=Schedule.bells(Schedule.day());
        for(int i=0;i<bells.length;i++) addLesson(i,bells[i]);
        TextView note=new TextView(this);note.setText("Нажми на урок, чтобы добавить предмет, оценку и ДЗ. Время звонков сохранено в приложении.");note.setTextColor(0xff888888);note.setTextSize(12);note.setPadding(0,18,0,0);root.addView(note);
        TextView diary=new TextView(this);diary.setText("УВЕДОМЛЕНИЯ ДНЕВНИКА  →");diary.setTextColor(Color.WHITE);diary.setBackgroundColor(0xff333333);diary.setPadding(16,14,16,14);diary.setGravity(Gravity.CENTER);diary.setOnClickListener(v->showDiary());LinearLayout.LayoutParams dp=new LinearLayout.LayoutParams(-1,-2);dp.topMargin=12;root.addView(diary,dp);
        TextView scan=new TextView(this);scan.setText("РАСПОЗНАВАНИЕ ИЗ MAX  →");scan.setTextColor(Color.BLACK);scan.setBackgroundColor(Color.WHITE);scan.setPadding(16,14,16,14);scan.setGravity(Gravity.CENTER);scan.setOnClickListener(v->startActivity(new android.content.Intent(this,RecognizeActivity.class)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=24;root.addView(scan,p);
        setContentView(scroll);
    }
    void showDiary(){
        String raw=getSharedPreferences(DiaryInterpreter.REVIEW_PREF,MODE_PRIVATE).getString("items","[]");
        StringBuilder out=new StringBuilder();try{org.json.JSONArray a=new org.json.JSONArray(raw);for(int i=0;i<a.length();i++){org.json.JSONObject o=a.getJSONObject(i);String type=o.optString("type","other");String label="homework".equals(type)?"ДОМАШНЕЕ ЗАДАНИЕ":"grade".equals(type)?"ОЦЕНКА":"УВЕДОМЛЕНИЕ";out.append(label).append("\n");if(!o.optString("subject").isEmpty())out.append("Предмет: ").append(o.optString("subject")).append("\n");if(o.optInt("grade",-1)>0)out.append("Оценка: ").append(o.optInt("grade")).append("\n");out.append(o.optString("text")).append("\n\n");}}catch(Exception ignored){}
        if(out.length()==0)out.append("Пока нет новых уведомлений от «Моя школа Дневник».\n\nВключи доступ приложению в настройках доступа к уведомлениям Android. Можно оставить уведомления тихими, но не отключай их полностью.");
        TextView body=new TextView(this);body.setText(out.toString());body.setTextColor(Color.WHITE);body.setPadding(20,12,20,12);
        new AlertDialog.Builder(this).setTitle("Уведомления дневника").setView(new ScrollView(this){{addView(body);}}).setPositiveButton("ЗАКРЫТЬ",null).setNeutralButton("РАЗРЕШИТЬ ДОСТУП",(d,w)->startActivity(new android.content.Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))).show();
    }
    void addLesson(int i,String time){
        String s=Schedule.subject(this,Schedule.day(),i),g=Schedule.grade(this,Schedule.day(),i),h=Schedule.homework(this,Schedule.day(),i);
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(0,12,0,12);
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        TextView name=new TextView(this);name.setText((i+1)+". "+(s.isEmpty()?"Добавить предмет":s));name.setTextColor(s.isEmpty()?0xff888888:Color.WHITE);name.setTextSize(16);name.setTypeface(null,Typeface.BOLD);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        TextView t=new TextView(this);t.setText(time);t.setTextColor(0xffbbbbbb);t.setTextSize(12);row.addView(t);
        String room=Schedule.room(this,Schedule.day(),i);
        if(!room.isEmpty()){TextView rm=new TextView(this);rm.setText("  каб. "+room);rm.setTextColor(0xff999999);rm.setTextSize(12);row.addView(rm);}
        if(!g.isEmpty()){TextView gr=new TextView(this);gr.setText("   "+g);gr.setTextColor(Color.WHITE);gr.setTextSize(15);gr.setTypeface(null,Typeface.BOLD);row.addView(gr);}
        box.addView(row);
        if(!h.isEmpty()){TextView hw=new TextView(this);hw.setText("ДЗ: "+h);hw.setTextColor(0xffcccccc);hw.setTextSize(13);hw.setPadding(22,5,0,0);box.addView(hw);}
        View line=new View(this);line.setBackgroundColor(0xff333333);box.addView(line,new LinearLayout.LayoutParams(-1,1));
        box.setOnClickListener(v->edit(i));list.addView(box);
    }
    void edit(int i){
        final int d=Schedule.day();
        LinearLayout form=new LinearLayout(this);form.setPadding(20,8,20,0);form.setOrientation(1);
        EditText s=input("Предмет",Schedule.subject(this,d,i));
        EditText rm=input("Кабинет",Schedule.room(this,d,i));
        EditText g=input("Оценка (если есть)",Schedule.grade(this,d,i));
        EditText h=input("Домашнее задание (если есть)",Schedule.homework(this,d,i));
        form.addView(s);form.addView(rm);form.addView(g);form.addView(h);
        new AlertDialog.Builder(this).setTitle("Урок "+(i+1)).setView(form).setNegativeButton("Отмена",null)
            .setPositiveButton("Сохранить",(dlg,w)->{
                Schedule.save(this,d,i,s.getText().toString(),rm.getText().toString(),g.getText().toString(),h.getText().toString());
                TodayWidget.update(this);
                render();
            }).show();
    }
    EditText input(String hint,String value){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setText(value);e.setTextColor(Color.WHITE);e.setHintTextColor(0xff888888);return e;}
}
