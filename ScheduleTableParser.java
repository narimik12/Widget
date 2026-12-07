package ru.arduinfo.schoolwidget;

import java.util.*;
import java.util.regex.*;

/**
 * Разбор TSV-координат Tesseract: находит заголовок 6А и читает только его предметную/кабинетную колонку.
 * Строки уроков всегда занимают позиции 1..8 (пустые, если строка не найдена), поэтому номер урока
 * никогда не сдвигается относительно строки таблицы.
 */
public final class ScheduleTableParser {
    public static final class Result {
        public int day=-1;
        public String date="";
        /** Всегда 8 элементов: [предмет, кабинет] для уроков 1..8. Пустые строки — не распознаны. */
        public final List<String[]> lessons=new ArrayList<>();
        /** Непустой текст = фатальная ошибка, сохранять нельзя. */
        public String error="";
        /** Некритичные предупреждения, показываются на экране проверки. */
        public final List<String> warnings=new ArrayList<>();
    }

    private static final class W {
        final String text; final int x,y,w,h;
        W(String text,int x,int y,int w,int h){this.text=text;this.x=x;this.y=y;this.w=w;this.h=h;}
        static W fromTsv(String[] a){ return new W(a.length>11?a[11].trim():"", i(a,6), i(a,7), i(a,8), i(a,9)); }
        int cx(){return x+w/2;}
        int cy(){return y+h/2;}
        int right(){return x+w;}
        int bottom(){return y+h;}
        static W union(W a,W b){
            int nx=Math.min(a.x,b.x), ny=Math.min(a.y,b.y);
            int nr=Math.max(a.right(),b.right()), nb=Math.max(a.bottom(),b.bottom());
            return new W(a.text+" "+b.text,nx,ny,nr-nx,nb-ny);
        }
    }

    private static int i(String[] a,int n){try{return Integer.parseInt(a[n].trim());}catch(Exception e){return 0;}}

    public static Result parse(String tsv){
        Result r=new Result();
        List<W> words=new ArrayList<>();
        if(tsv!=null){
            for(String line:tsv.split("\\r?\\n")){
                String[] a=line.split("\\t",12);
                if(a.length<12)continue;
                W w=W.fromTsv(a);
                if(!w.text.isEmpty()&&w.w>0&&w.h>0)words.add(w);
            }
        }
        if(words.isEmpty()){r.error="Текст на снимке не распознан. Сделай снимок крупнее и резче.";return r;}

        int top=Integer.MAX_VALUE;
        for(W w:words)top=Math.min(top,w.y);

        W target=findHeader(words,top);
        if(target==null){
            r.error="Не найден заголовок столбца 6А. Убедись, что верхняя строка таблицы попала в кадр.";
            return r;
        }

        // Колонка «каб.» справа от 6А задаёт границу между предметом и кабинетом.
        W cab=null; int best=Integer.MAX_VALUE;
        int cabMaxDx=Math.max(60,6*target.w), cabMaxDy=Math.max(35,target.h);
        for(W w:words){
            if(!norm(w.text).startsWith("каб"))continue;
            int dx=w.cx()-target.cx(), dy=Math.abs(w.cy()-target.cy());
            if(dx>0&&dx<cabMaxDx&&dy<cabMaxDy&&dx<best){best=dx;cab=w;}
        }
        if(cab==null){
            r.error="Нашёл 6А, но не смог определить границу колонки «каб.». Сделай снимок крупнее.";
            return r;
        }
        int step=cab.cx()-target.cx();
        int left=(int)(target.cx()-step*0.48);
        int split=(target.cx()+cab.cx())/2;
        int right=(int)(cab.cx()+step*0.48);

        // Дата и день недели — только в области над таблицей, чтобы не брать слова из ячеек.
        findDateAndDay(words,target,r);

        // Номер урока — в колонке слева от предметов, строго внутри окна под заголовком.
        int rowH=Math.max(22,target.h*2);
        int ytol=Math.max(12,rowH/3);
        TreeMap<Integer,Integer> rowY=new TreeMap<>();
        for(W w:words){
            if(!w.text.matches("[1-8]"))continue;
            if(w.cx()>=left||w.cx()<left-3*step)continue;
            if(w.cy()<=target.bottom()||w.cy()>=target.cy()+10*rowH)continue;
            rowY.putIfAbsent(Integer.parseInt(w.text),w.cy());
        }

        boolean approximate=false;
        int[] ys=new int[8];
        if(rowY.isEmpty()){
            // Номера не найдены: строки идут регулярно от заголовка. Результат приблизительный.
            approximate=true;
            for(int n=1;n<=8;n++)ys[n-1]=target.bottom()+rowH/2+rowH*(n-1);
        }else{
            // Шаг строки оцениваем по найденным номерам, отсутствующие строки достраиваем от ближайшего.
            int firstN=rowY.firstKey(), lastN=rowY.lastKey();
            int firstY=rowY.get(firstN), lastY=rowY.get(lastN);
            double rowStep=(lastN>firstN)?(lastY-firstY)/(double)(lastN-firstN):rowH;
            for(int n=1;n<=8;n++){
                Integer cy=rowY.get(n);
                if(cy!=null){ys[n-1]=cy;continue;}
                approximate=true;
                int anchorN=rowY.floorKey(n)!=null?rowY.floorKey(n):rowY.ceilingKey(n);
                int anchorY=rowY.get(anchorN);
                ys[n-1]=(int)Math.round(anchorY+(n-anchorN)*rowStep);
            }
        }

        boolean anySubject=false;
        for(int n=1;n<=8;n++){
            int cy=ys[n-1];
            String subj=clean(collect(words,left,split,cy,ytol));
            String room=clean(collect(words,split,right,cy,ytol));
            if(!subj.isEmpty())anySubject=true;
            r.lessons.add(new String[]{subj,room});
        }

        if(!anySubject){
            r.error="Столбец 6А найден, но предметы не удалось прочитать. Сделай снимок крупнее и резче.";
            return r;
        }
        if(approximate)r.warnings.add("Не все номера уроков найдены, строки определены приблизительно. Проверь каждую строку.");
        if(r.day<0)r.warnings.add("День недели не распознан. Выбери его вручную перед сохранением.");
        return r;
    }

    /** Заголовок 6А: сначала слитный токен «6а»/«6a», затем «6» + «А» рядом. Классы «6Б» и т.п. не подходят. */
    private static W findHeader(List<W> words,int top){
        int limit=300;
        for(W w:words){
            if(w.cy()-top>=limit)continue;
            if(norm(w.text).equals("6а"))return w;
        }
        for(W w:words){
            if(w.cy()-top>=limit)continue;
            if(!norm(w.text).equals("6"))continue;
            for(W p:words){
                if(p==w||!norm(p.text).equals("а"))continue;
                if(Math.abs(p.cy()-w.cy())>Math.max(w.h,8))continue;
                int gap=p.x-w.right();
                if(gap>=0&&gap<=2*Math.max(w.h,8))return W.union(w,p);
            }
        }
        return null;
    }

    private static void findDateAndDay(List<W> words,W target,Result r){
        Pattern datePattern=Pattern.compile("(\\d{1,2})[.]([0-1]?\\d)[.]((?:20)?\\d{2})");
        for(W w:words){
            if(w.cy()>target.cy())continue;
            Matcher m=datePattern.matcher(w.text);
            if(m.find()&&r.date.isEmpty()){
                r.date=m.group();
                int d=dayFromToken(w.text.toLowerCase(Locale.ROOT));
                if(d>0&&r.day<0)r.day=d;
            }
        }
        if(r.day<0){
            for(W w:words){
                if(w.cy()>target.cy())continue;
                int d=dayFromToken(w.text.toLowerCase(Locale.ROOT));
                if(d>0){r.day=d;break;}
            }
        }
    }

    /** Понедельник=1 … Суббота=6, совпадает с индексом Schedule.DAYS. */
    private static int dayFromToken(String z){
        String t=z.replaceAll("[^а-я]","");
        if(t.equals("пн")||t.startsWith("понед"))return 1;
        if(t.equals("вт")||t.startsWith("вторн"))return 2;
        if(t.equals("ср")||t.startsWith("сред"))return 3;
        if(t.equals("чт")||t.startsWith("четв"))return 4;
        if(t.equals("пт")||t.startsWith("пятн"))return 5;
        if(t.equals("сб")||t.startsWith("суббот"))return 6;
        return -1;
    }

    private static String collect(List<W> a,int x1,int x2,int cy,int tol){
        List<W> q=new ArrayList<>();
        for(W w:a)if(w.cx()>=x1&&w.cx()<x2&&Math.abs(w.cy()-cy)<=tol)q.add(w);
        q.sort(Comparator.comparingInt(w->w.x));
        StringBuilder b=new StringBuilder();
        for(W w:q){if(b.length()>0)b.append(' ');b.append(w.text);}
        return b.toString();
    }
    private static String clean(String s){return s.replaceAll("\\s+"," ").replaceAll("^[|.,;:]+|[|.,;:]+$","").trim();}
    private static String norm(String s){return s.toLowerCase(Locale.ROOT).replace('a','а').replaceAll("\\s+","").replaceAll("[^а-я0-9]","");}
}
