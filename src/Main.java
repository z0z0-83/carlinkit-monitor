package org.example.carlinkit.monitor;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.Locale;
import static org.example.carlinkit.monitor.Core.*;

public final class Main extends Activity {
    SharedPreferences p;
    Options o;
    LinearLayout list,tabs;
    ScrollView scroll;
    FrameLayout preview;
    TextView state,details,sample,feedback,coords;
    Button start;
    int tab;
    final Handler handler=new Handler(Looper.getMainLooper());
    final Runnable tick=new Runnable(){public void run(){update();handler.postDelayed(this,tab==4?1000:2000);}};
    int fg,muted,accent,bg,panel;
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    LinearLayout box(boolean row){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(row?0:1);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    void stretch(LinearLayout l,View v){
        l.addView(v,new LinearLayout.LayoutParams(0,-2,1));
    }
    TextView label(String t,int size,int color){
        TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);
        v.setPadding(dp(6),dp(5),dp(6),dp(5));return v;
    }
    GradientDrawable background(int color){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));return d;
    }
    Button button(String t,Runnable action){
        Button b=new Button(this);b.setText(t);b.setTextSize(14);b.setAllCaps(false);b.setTextColor(fg);
        b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(4),0,dp(4),0);
        b.setBackground(background(panel));b.setOnClickListener(v->action.run());return b;
    }
    void add(LinearLayout l,Button b){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(44),1);
        params.setMargins(dp(2),dp(3),dp(2),dp(3));l.addView(b,params);
    }
    void row(String name,Runnable action){
        LinearLayout l=box(true);add(l,button(name,action));list.addView(l);
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);p=Options.prefs(this);Monitor.journal(this);
        if(b!=null)tab=b.getInt("tab");
        build();
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("tab",tab);}
    void build(){
        o=new Options(this);
        bg=o.light?0xffe6edf3:0xff0a111c;panel=o.light?0xfffcfdff:0xff162334;
        fg=o.light?0xff101f30:0xfff0f6ff;muted=o.light?0xff495e73:0xffa5b8ce;
        accent=o.light?0xff006857:0xff51dfc2;
        LinearLayout root=box(true);root.setBackgroundColor(bg);
        root.setOnApplyWindowInsetsListener((v,i)->{
            Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(a.left+dp(10),a.top+dp(8),a.right+dp(10),a.bottom+dp(8));return i;
        });
        LinearLayout left=box(false);
        left.addView(label("Carlinkit Monitor   /   0.2",18,fg));
        state=label("",14,accent);left.addView(state);
        preview=new FrameLayout(this);preview.setBackground(background(o.light?0xffa9bacc:0xff293c50));
        left.addView(preview,-1,dp(112));
        sample=label("",12,muted);left.addView(sample);
        LinearLayout control=box(true);
        start=button("Запуск",()->{
            if(!Settings.canDrawOverlays(this)){
                try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
                catch(ActivityNotFoundException e){Monitor.message="Разрешите показ поверх приложений в Android";}
            }else try{startForegroundService(new Intent(this,Monitor.class));}
            catch(RuntimeException e){Monitor.message="Система отклонила запуск";}
        });
        start.setTextColor(accent);add(control,start);
        add(control,button("Стоп",()->{stopService(new Intent(this,Monitor.class));Monitor.message="";}));
        left.addView(control);feedback=label("",12,muted);left.addView(feedback);
        ScrollView side=new ScrollView(this);side.addView(left);
        root.addView(side,new LinearLayout.LayoutParams(0,-1,.34f));
        LinearLayout right=box(false);right.setPadding(dp(12),0,0,0);
        tabs=box(true);right.addView(tabs);
        scroll=new ScrollView(this);list=box(false);scroll.addView(list);
        right.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(right,new LinearLayout.LayoutParams(0,-1,.66f));
        setContentView(root);page();
        preview.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol || b-t!=ob-ot)v.post(this::drawSample);});
    }
    void change(SharedPreferences.Editor editor,boolean rebuild){
        editor.apply();o=new Options(this);
        if(Monitor.live!=null)Monitor.live.refresh();
        if(rebuild)page();else {drawSample();update();}
    }
    void toggle(String key,String text,boolean def){
        Switch sw=new Switch(this);sw.setText(text);sw.setTextColor(fg);sw.setTextSize(16);
        sw.setMinHeight(dp(46));sw.setPadding(dp(6),0,dp(6),0);sw.setChecked(p.getBoolean(key,def));
        sw.setOnCheckedChangeListener((v,checked)->{
            if(!checked && java.util.Arrays.asList("temp","cpu","ram","free","status","peak").contains(key)
                    && (o.temp?1:0)+(o.cpu?1:0)+(o.ram?1:0)+(o.free?1:0)+(o.status?1:0)+(o.peak?1:0)==1){
                sw.setChecked(true);Monitor.message="Оставьте хотя бы один показатель";return;
            }
            Monitor.message="";change(p.edit().putBoolean(key,checked),false);
        });
        list.addView(sw,-1,-2);
    }
    void choice(String key,String name,int def,String... values){
        list.addView(label(name,13,muted));
        LinearLayout bar=box(true);
        for(int i=0;i<values.length;i++){
            int n=i;
            Button b=button(values[i],()->{
                change(p.edit().putInt(key,n),true);
                if(key.equals("theme"))build();
            });
            if(o.get(key,def)==i){b.setTextColor(bg);b.setBackground(background(accent));}
            add(bar,b);
        }
        list.addView(bar);
    }
    void slider(String key,String name,int min,int max,int def){
        int value=o.get(key,def);
        TextView title=label(name+"   "+value,14,fg);list.addView(title);
        SeekBar s=new SeekBar(this);s.setMax(max-min);s.setProgress(value-min);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int v,boolean user){
                if(user){
                    title.setText(name+"   "+(min+v));
                    p.edit().putInt(key,min+v).apply();o=new Options(Main.this);drawSample();
                }
            }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){if(Monitor.live!=null)Monitor.live.refresh();}
        });
        list.addView(s,-1,dp(38));
    }
    void color(String key,String title,int value){
        LinearLayout l=box(true);stretch(l,label(title,15,fg));
        EditText text=new EditText(this);text.setSingleLine();text.setTextColor(fg);
        text.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        text.setText(String.format(Locale.ROOT,"#%06X",value&0xffffff));stretch(l,text);
        Button b=button("Применить",()->{
            String hex=text.getText().toString().trim();
            if(!hex.matches("#[0-9a-fA-F]{6}")){text.setError("Формат #RRGGBB");return;}
            change(p.edit().putInt(key,Color.parseColor(hex)),true);
        });b.setTextColor(value);b.setBackground(background(Color.luminance(value)>.4?0xff1a2531:0xffedf4fa));
        add(l,b);list.addView(l);
    }
    void page(){
        tabs.removeAllViews();list.removeAllViews();details=null;coords=null;
        String[] names={"Обзор","Вид","Цвет","Место","Данные"};
        for(int i=0;i<names.length;i++){
            int n=i;Button b=button(names[i],()->{tab=n;page();scroll.scrollTo(0,0);});
            if(tab==i)b.setTextColor(accent);add(tabs,b);
        }
        switch(tab){
        case 0:
            choice("sensor","Источник температуры • смена сбросит статистику",0,"Штатный LTE","ЦП 0–0","ЦП 1–0");
            list.addView(label("По имени  /  "+TYPES[o.sensor],14,accent));
            choice("period","Интервал измерений, с",2,"2","3","5","10","15");
            toggle("temp","Температура",true);
            toggle("cpu","Общая загрузка ЦП",false);
            toggle("ram","Занято ОЗУ, %",false);
            toggle("free","Доступно ОЗУ, МиБ",false);
            toggle("status","Тепловой статус Android • 0–6",false);
            toggle("peak","Максимум температуры за сеанс",false);
            toggle("boot","Автозапуск после загрузки Android",false);
            choice("delay","Задержка измерений, с",3,"0","15","30","60","90");break;
        case 1:
            choice("style","Оформление",1,"Минимал","Стекло","Цифры","Расшир.");
            choice("theme","Тема",0,"Тёмная","Светлая","Система");
            toggle("icon","Термометр",true);toggle("unit","Показывать °C",true);
            toggle("vertical","Вертикально",false);
            choice("align","Вертикальные строки",1,"Слева","По центру","Справа");
            slider("padding","Внутренний отступ, dp",0,12,3);
            slider("gap","Межстрочный интервал, dp",0,12,2);
            slider("scale","Масштаб, %",60,175,100);slider("font","Шрифт, dp",14,40,22);
            if(o.style!=0)slider("bg","Непрозрачность фона, %",0,100,76);
            slider("alpha","Непрозрачность окна, %",0,100,90);
            list.addView(label("При пропуске касаний действует предел Android. Дополнительные строки включаются в «Обзоре».",13,muted));break;
        case 2:
            choice("mode","Менять цвет",0,"Значок","Цифры","Всё","Фикс.");
            color(o.light?"day":"night","Текст темы",o.text());
            String[] levels={"Норма","Повышенная","Высокая","Критическая"};
            for(int i=0;i<4;i++)color("c"+i,levels[i],o.colors[i]);
            list.addView(label("Пороги выбранной зоны, °C • ориентиры пользователя",13,muted));
            LinearLayout limits=box(true);EditText[] fields=new EditText[3];
            for(int i=0;i<3;i++){
                EditText e=new EditText(this);e.setInputType(InputType.TYPE_CLASS_NUMBER);e.setTextColor(fg);
                e.setText(""+o.limits[i]);fields[i]=e;stretch(limits,e);
            }
            add(limits,button("Сохранить",()->{
                try{
                    int prev=-1;SharedPreferences.Editor edit=p.edit();
                    for(int i=0;i<3;i++){
                        int x=Integer.parseInt(fields[i].getText().toString());
                        if(x<=prev||x>125)throw new NumberFormatException();
                        edit.putInt("t"+o.sensor+i,x);prev=x;
                    }
                    change(edit,true);
                }catch(NumberFormatException e){fields[0].setError("От 0 до 125 по возрастанию");}
            }));list.addView(limits);break;
        case 3:
            choice("touch","Режим касаний",o.touch,"Свободный","Фиксация","Пропуск");
            list.addView(label("Свободный — перетаскивание и удержание. Фиксация — только удержание. Пропуск — касания проходят сквозь окно, вход через значок.",13,muted));
            toggle("full","Использовать всю доступную площадь экрана",true);
            coords=label("",14,accent);list.addView(coords);
            LinearLayout moves=box(true);
            for(String s:new String[]{"←","↑","↓","→"})add(moves,button(s,()->{
                Monitor m=Monitor.live;if(m==null||m.dial==null){Monitor.message="Сначала запустите монитор";return;}
                m.move(m.lp.x+(s.equals("←")?-1:s.equals("→")?1:0),
                       m.lp.y+(s.equals("↑")?-1:s.equals("↓")?1:0));m.save();update();
            }));
            list.addView(moves);
            LinearLayout anchors=box(true);
            String[] positions={"↖","↗","Центр","↙","↘"};
            for(int i=0;i<5;i++){
                int n=i;
                add(anchors,button(positions[i],()->change(p.edit()
                        .putFloat("x",n==2?.5f:n==1||n==4?1:0)
                        .putFloat("y",n==2?.5f:n>=3?1:0),false)));
            }
            list.addView(anchors);
            toggle("magnet","Прилипание к краям экрана",true);
            slider("snap","Дистанция, пикс.",0,30,8);
            choice("hold","Удержание для настроек, мс",2,"500","750","1000","1500","2000");
            list.addView(label("Системная панель может закрывать виджет. Для возврата используйте центр.",13,muted));
            row("Вернуть в центр и сделать видимым",()->change(p.edit().putFloat("x",.5f).putFloat("y",.5f).putInt("alpha",90),true));
            row("Сбросить положение",()->change(p.edit().remove("x").remove("y"),true));break;
        case 4:
            details=label("",15,fg);list.addView(details);
            row("Сбросить статистику",()->{Monitor m=Monitor.live;if(m!=null){m.reset();m.refresh();update();}});
            list.addView(label("Диагностический CSV • до 2 × 128 КиБ",14,muted));
            LinearLayout log=box(true);
            for(int n:new int[]{15,30,0})add(log,button(n==0?"Выключить":n+" мин",()->{
                if(n>0 && (Monitor.live==null||!Monitor.live.ready)){Monitor.message="Сначала запустите монитор";return;}
                Monitor.log.enable(SystemClock.elapsedRealtime(),n);Monitor.message="";update();
            }));
            list.addView(log);
            row("Экспорт CSV",()->{
                try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("text/csv").putExtra(Intent.EXTRA_TITLE,"Monitor.csv"),7);}
                catch(ActivityNotFoundException e){Monitor.message="Нет системного выбора файла";}
            });
            row("Очистить журнал и отключить запись",()->{
                try{Monitor.log.clear();Monitor.message="Журнал очищен";}catch(IOException e){Monitor.message="Ошибка очистки";}
            });break;
        }
        drawSample();update();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==7 && result==RESULT_OK && data!=null && data.getData()!=null){
            Uri uri=data.getData();
            new Thread(()->{
                String msg;
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    Monitor.log.export(out);msg="CSV сохранён";
                }catch(Exception e){msg="Ошибка экспорта";}
                String resultText=msg;handler.post(()->Monitor.message=resultText);
            }).start();
        }
    }
    // Только явный разовый запрос через штатный dumpsys. На диск ничего не пишется.
    @Override public void dump(String prefix, FileDescriptor fd, PrintWriter out, String[] args){
        if(args!=null && java.util.Arrays.asList(args).contains("monitor-zones")){
            for(int z=0;z<84;z++){
                String base="/sys/class/thermal/thermal_zone"+z+"/";
                String name="?",value="NA";
                try{
                    String t=Monitor.line(base+"type");
                    if(t!=null && t.matches("[a-zA-Z0-9_-]+"))name=t;
                    value=Integer.toString(Integer.parseInt(Monitor.line(base+"temp")));
                }catch(IOException|RuntimeException e){value=e.getClass().getSimpleName();}
                out.println("CMZONE "+z+" "+name+" "+value);
            }
            return;
        }
        super.dump(prefix,fd,out,args);
    }
    void drawSample(){
        if(preview.getWidth()==0)return;
        preview.removeAllViews();
        Dial d=new Dial(this,o,preview.getWidth()-dp(8),preview.getHeight()-dp(8));
        d.setAlpha(o.lock?Math.min(o.opacity(),getSystemService(android.hardware.input.InputManager.class).getMaximumObscuringOpacityForTouch()):o.opacity());
        d.show(54000,new Heat().update(54000,o.limits,0),17,62,2820,0,58000);
        preview.addView(d,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        sample.setText("Пример • условные значения");
    }
    void set(TextView v,String s){if(!s.contentEquals(v.getText()))v.setText(s);}
    void update(){
        Monitor m=Monitor.live;long now=SystemClock.elapsedRealtime();
        set(start,m!=null||Settings.canDrawOverlays(this)?"Запуск":"Разрешить");
        boolean active=m!=null&&m.ready;
        String value=active?degrees(m.stats.fresh(now,o.period)):"N/A";
        set(state,active&&!o.temp?"Монитор работает":m==null?"Выключен":!active?"Задержка запуска":value.equals("N/A")?"Работает • N/A":"Сейчас   "+value+" °C");
        set(feedback,Monitor.message);
        if(coords!=null)set(coords,m==null||m.dial==null?"Для точной настройки нажмите «Запуск»":
                "X  "+m.lp.x+"     Y  "+m.lp.y+"      •      Шаг 1 пиксель");
        if(details==null)return;
        String s="Датчик  "+TYPES[o.sensor]+"  •  °C\n/sys/class/thermal/thermal_zone"+(active&&m.last.zone>=0?m.last.zone:"?")+"/temp  ÷ 1000\n";
        if(active){
            Stats a=m.stats;
            s+=m.reason+"  •  "+(m.lastWall==0?"нет измерений":android.text.format.DateFormat.format("HH:mm:ss",m.lastWall))+
                "\nСеанс   "+android.text.format.DateUtils.formatElapsedTime((now-m.start)/1000)+
                "\nСейчас  "+value+"    Мин.  "+degrees(a.min)+"    Макс.  "+degrees(a.max)+"    Сред.  "+degrees(a.mean())+
                "\nМакс. статус   "+(a.peak<0?"N/A":a.peak)+
                "\nЦП   "+(o.cpu?m.cpuReason:"выкл.")+"    ОЗУ   "+(o.ram||o.free?m.ramReason:"выкл.")+
                "\nThermal API   "+(o.status?m.statusReason:"выкл.");
        }else s+="Для проверки источников запустите монитор и включите нужные показатели.";
        set(details,s+"\nЖурнал   "+(Monitor.log.active(now)?"идёт запись":"выкл."));
    }
    @Override public void onResume(){super.onResume();tick.run();}
    @Override public void onPause(){handler.removeCallbacks(tick);super.onPause();}
}
