package ru.arduinfo.schoolwidget;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.media.projection.MediaProjection;
import android.hardware.display.VirtualDisplay;
import android.hardware.display.DisplayManager;
import android.media.ImageReader;
import android.media.Image;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.widget.*;
import android.graphics.Color;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.*;
import java.nio.ByteBuffer;

/** Явный захват текущего экрана после системного согласия; OCR полностью локальный. */
public class RecognizeActivity extends Activity {
    private static final int REQUEST_CAPTURE=71;
    private static final int MAX_FRAME_ATTEMPTS=20;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private final Handler handler=new Handler(Looper.getMainLooper());

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        // Прозрачная Activity не закрывает фотографию MAX: захват должен видеть экран под ней.
        TextView t=new TextView(this);
        t.setText("Подтверди захват экрана в системном окне Android.");
        t.setTextColor(Color.WHITE);
        t.setTextSize(1);
        t.setAlpha(0.01f);
        setContentView(t);
        if(b!=null){finish();return;} // процесс восстановлен после выгрузки: проекция потеряна, просим повторить с плитки
        MediaProjectionManager m=(MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        startActivityForResult(m.createScreenCaptureIntent(),REQUEST_CAPTURE);
    }

    @Override protected void onActivityResult(int req,int result,Intent data){
        super.onActivityResult(req,result,data);
        if(req!=REQUEST_CAPTURE)return;
        if(result!=RESULT_OK||data==null){finish();return;}
        MediaProjectionManager m=(MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        projection=m.getMediaProjection(result,data);
        if(projection==null){showError("Android не выдал доступ к захвату экрана. Повтори попытку.");return;}
        startCapture();
    }

    private void startCapture(){
        DisplayMetrics dm=new DisplayMetrics();
        ((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
        int w=dm.widthPixels,h=dm.heightPixels,d=dm.densityDpi;
        reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
        display=projection.createVirtualDisplay("ScheduleOCR",w,h,d,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
        pollFrame(0);
    }

    /** Ждём первый кадр: ImageReader может вернуть null, пока экран ещё не отрисован. */
    private void pollFrame(final int attempt){
        handler.postDelayed(()->{
            if(reader==null)return;
            Image image=null;
            try{image=reader.acquireLatestImage();}catch(Exception ignored){}
            if(image==null){
                if(attempt+1<MAX_FRAME_ATTEMPTS)pollFrame(attempt+1);
                else{cleanup();showError("Не удалось получить изображение экрана. Повтори попытку.");}
                return;
            }
            Bitmap bmp;
            try{bmp=imageToBitmap(image);}
            catch(Exception e){cleanup();showError("Не удалось прочитать кадр экрана: "+e.getMessage());return;}
            finally{image.close();}
            cleanup();
            new Thread(()->runOcr(bmp)).start();
        },attempt==0?600:150);
    }

    private Bitmap imageToBitmap(Image image){
        Image.Plane plane=image.getPlanes()[0];
        ByteBuffer buf=plane.getBuffer();
        int px=plane.getPixelStride(), row=plane.getRowStride();
        Bitmap padded=Bitmap.createBitmap(row/px,image.getHeight(),Bitmap.Config.ARGB_8888);
        padded.copyPixelsFromBuffer(buf);
        Bitmap out=Bitmap.createBitmap(padded,0,0,image.getWidth(),image.getHeight());
        padded.recycle();
        return out;
    }

    private void runOcr(Bitmap bmp){
        TessBaseAPI api=null;
        try{
            File root=new File(getFilesDir(),"tesseract");
            File td=new File(root,"tessdata");
            if(!td.exists())td.mkdirs();
            File trained=new File(td,"rus.traineddata");
            if(!trained.exists())copyAsset("tessdata/rus.traineddata",trained);
            api=new TessBaseAPI();
            if(!api.init(root.getAbsolutePath(),"rus"))throw new Exception("Tesseract не смог загрузить русскую модель.");
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
            api.setImage(bmp);
            String text=api.getTSVText(0);
            ScheduleTableParser.Result parsed=ScheduleTableParser.parse(text==null?"":text);
            runOnUiThread(()->showResult(parsed));
        }catch(Exception e){
            runOnUiThread(()->showError("Ошибка OCR: "+e.getMessage()));
        }finally{
            if(api!=null)api.end();
            bmp.recycle();
        }
    }

    private void copyAsset(String name,File out)throws IOException{
        try(InputStream in=getAssets().open(name);OutputStream os=new FileOutputStream(out)){
            byte[] b=new byte[8192];
            int n;
            while((n=in.read(b))>0)os.write(b,0,n);
        }
    }

    private void showResult(ScheduleTableParser.Result parsed){
        if(isFinishing())return;
        if(!parsed.error.isEmpty()){showError(parsed.error);return;}
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(1);
        form.setPadding(18,8,18,0);
        TextView info=new TextView(this);
        info.setText("Найден столбец 6А"+(parsed.date.isEmpty()?"":" · "+parsed.date)+". Проверь предметы и кабинеты перед сохранением.");
        info.setTextColor(Color.WHITE);
        form.addView(info);
        for(String w:parsed.warnings){
            TextView warn=new TextView(this);
            warn.setText(w);
            warn.setTextColor(0xffbbbbbb);
            warn.setPadding(0,8,0,0);
            form.addView(warn);
        }
        Spinner day=new Spinner(this);
        String[] dayNames={"Воскресенье","Понедельник","Вторник","Среда","Четверг","Пятница","Суббота"};
        day.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,dayNames));
        // Если день не распознан, по умолчанию стоит понедельник, но предупреждение выше обязывает проверить.
        day.setSelection(parsed.day>=0?parsed.day:1);
        form.addView(day);
        java.util.ArrayList<EditText> subjects=new java.util.ArrayList<>(), rooms=new java.util.ArrayList<>();
        for(int i=0;i<parsed.lessons.size();i++){
            String[] row=parsed.lessons.get(i);
            TextView label=new TextView(this);
            label.setText("Урок "+(i+1));
            label.setTextColor(0xffaaaaaa);
            label.setPadding(0,12,0,0);
            form.addView(label);
            EditText sub=new EditText(this);
            sub.setSingleLine(true);
            sub.setHint("Предмет");
            sub.setText(row[0]);
            sub.setTextColor(Color.WHITE);
            form.addView(sub);
            EditText room=new EditText(this);
            room.setSingleLine(true);
            room.setHint("Кабинет");
            room.setText(row[1]);
            room.setTextColor(Color.WHITE);
            form.addView(room);
            subjects.add(sub);
            rooms.add(room);
        }
        ScrollView sc=new ScrollView(this);
        sc.addView(form);
        new android.app.AlertDialog.Builder(this)
            .setTitle("Проверка расписания 6А")
            .setView(sc)
            .setNegativeButton("НЕПРАВИЛЬНО",(x,y)->finish())
            .setPositiveButton("ПОДТВЕРДИТЬ",(x,y)->{
                int d=day.getSelectedItemPosition();
                java.util.ArrayList<String[]> rows=new java.util.ArrayList<>();
                for(int i=0;i<subjects.size();i++)
                    rows.add(new String[]{subjects.get(i).getText().toString().trim(),rooms.get(i).getText().toString().trim()});
                Schedule.importDay(this,d,rows);
                TodayWidget.update(this);
                new android.app.AlertDialog.Builder(this)
                    .setMessage("Расписание 6А сохранено на "+Schedule.DAYS[d]+". Виджет обновлён.")
                    .setPositiveButton("ОК",(a,b)->finish())
                    .show();
            })
            .setOnCancelListener(x->finish())
            .show();
    }

    private void showError(String s){
        if(isFinishing())return;
        new android.app.AlertDialog.Builder(this).setMessage(s).setPositiveButton("ОК",(d,w)->finish()).show();
    }

    private void cleanup(){
        try{if(display!=null)display.release();}catch(Exception ignored){}
        try{if(reader!=null)reader.close();}catch(Exception ignored){}
        try{if(projection!=null)projection.stop();}catch(Exception ignored){}
        display=null;
        reader=null;
        projection=null;
    }

    @Override protected void onDestroy(){
        handler.removeCallbacksAndMessages(null);
        cleanup();
        super.onDestroy();
    }
}
