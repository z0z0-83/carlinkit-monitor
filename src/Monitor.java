package org.example.carlinkit.monitor;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.hardware.input.InputManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import static org.example.carlinkit.monitor.Core.*;

public final class Monitor extends Service {
    static Monitor live;
    static String message="";
    static Journal log;
    static Journal journal(Context c){
        if(log==null)log=new Journal(c.getFilesDir());
        return log;
    }
    final Handler ui=new Handler(Looper.getMainLooper());
    HandlerThread thread;
    Handler worker;
    WindowManager windows;
    WindowManager.LayoutParams lp;
    Dial dial;
    Options o;
    Stats stats=new Stats();
    Heat heat=new Heat();
    long start,lastWall;
    boolean ready,awake,running;
    int generation,spanX,spanY;
    String reason="Ожидание",cpuReason="Ожидание",statusReason="Ожидание",ramReason="Ожидание";
    Reading last=new Reading();
    static class Reading {
        int zone=-1,m=NA,cpu=-1,ram=-1,free=-1,status=-1;
        String reason="Доступен",cpuReason="Доступен",statusReason="Доступен",ramReason="Доступен";
        long at;
    }
    private final BroadcastReceiver screen=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){
            awake=getSystemService(PowerManager.class).isInteractive();
            if(awake)refresh();else pause();
        }
    };
    private final AppOpsManager.OnOpChangedListener ops=(op,pkg)->ui.post(()->{
        if(running && !Settings.canDrawOverlays(this))fail("Разрешение отозвано");
    });
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if("stop".equals(i==null?null:i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(!running){
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("monitor","Мониторинг",NotificationManager.IMPORTANCE_LOW));
            PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
            PendingIntent end=PendingIntent.getService(this,1,new Intent(this,Monitor.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
            try{
                startForeground(1,new Notification.Builder(this,"monitor").setSmallIcon(R.drawable.monitor)
                    .setContentTitle("Carlinkit Monitor").setContentText("Мониторинг температуры")
                    .setOngoing(true).setContentIntent(open).addAction(new Notification.Action.Builder(
                        (android.graphics.drawable.Icon)null,"Остановить",end).build()).build());
            }catch(RuntimeException e){fail("Система отклонила запуск службы");return START_NOT_STICKY;}
            if(!Settings.canDrawOverlays(this)){fail("Нет разрешения на показ");return START_NOT_STICKY;}
            // Отдельный контекст штатного дисплея учитывает его реальные границы и отступы.
            Context display=createDisplayContext(getSystemService(android.hardware.display.DisplayManager.class)
                    .getDisplay(Display.DEFAULT_DISPLAY));
            windows=display.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null)
                    .getSystemService(WindowManager.class);
            running=true;live=this;message="";journal(this);
            IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_ON);f.addAction(Intent.ACTION_SCREEN_OFF);
            registerReceiver(screen,f);
            getSystemService(AppOpsManager.class).startWatchingMode(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW,getPackageName(),ops);
            int delay=i!=null&&"boot".equals(i.getAction())?DELAY[Options.prefs(this).getInt("delay",3)]:0;
            ui.postDelayed(this::begin,delay*1000L);
        }else if(!ready)begin();
        return START_NOT_STICKY;
    }
    void begin(){
        if(!running || ready)return;
        thread=new HandlerThread("Monitor",android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();worker=new Handler(thread.getLooper());ready=true;
        start=SystemClock.elapsedRealtime();
        awake=getSystemService(PowerManager.class).isInteractive();
        refresh();
    }
    void fail(String why){message=why;stopSelf();}
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);refresh();}
    void reset(){
        stats=new Stats();lastWall=0;start=SystemClock.elapsedRealtime();
        last=new Reading();heat=new Heat();reason="Ожидание";
    }
    private Gesture gesture;
    private final class Gesture implements View.OnTouchListener,Runnable {
        final int slop=ViewConfiguration.get(Monitor.this).getScaledTouchSlop();
        float downX,downY;
        int x,y;
        boolean active,drag;
        void cancel(){
            ui.removeCallbacks(this);
            active=false;drag=false;
        }
        public void run(){
            if(!active||drag||dial==null)return;
            cancel();
            try{
                startActivity(new Intent(Monitor.this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        |Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
            }catch(SecurityException e){message="Android запретил открытие. Используйте значок.";}
        }
        public boolean onTouch(View v,MotionEvent e){
            int event=e.getActionMasked();
            if(event==MotionEvent.ACTION_DOWN){
                cancel();active=true;
                downX=e.getRawX();downY=e.getRawY();x=lp.x;y=lp.y;
                ui.postAtTime(this,e.getDownTime()+o.hold);
            }else if(active){
                if(event==MotionEvent.ACTION_CANCEL||event==MotionEvent.ACTION_POINTER_DOWN){
                    if(drag)move(x,y);
                    cancel();return true;
                }
                float dx=e.getRawX()-downX,dy=e.getRawY()-downY;
                if(!drag&&dx*dx+dy*dy>slop*slop){
                    ui.removeCallbacks(this);
                    if(o.touch!=0){cancel();return true;}
                    drag=true;
                }
                if(drag){
                    int tx=x+Math.round(dx),ty=y+Math.round(dy);
                    if(event==MotionEvent.ACTION_UP){
                        move(snap(tx,spanX,o.snap),snap(ty,spanY,o.snap));save();
                    }else move(tx,ty);
                }
                if(event==MotionEvent.ACTION_UP)cancel();
            }
            return true;
        }
    }
    void pause(){
        if(gesture!=null){gesture.cancel();gesture=null;}
        generation++;
        if(worker!=null)worker.removeCallbacksAndMessages(null);
        ui.removeCallbacks(expire);
        stats.current=NA;
        if(dial!=null){windows.removeViewImmediate(dial);dial=null;}
    }
    void refresh(){
        if(!running || !ready)return;
        pause();
        if(!Settings.canDrawOverlays(this)){fail("Нет разрешения на показ");return;}
        Options next=new Options(this);
        if(o!=null && o.sensor!=next.sensor)reset();
        if(o!=null && !java.util.Arrays.equals(o.limits,next.limits))heat=new Heat();
        o=next;
        if(!polling(running,awake,ready))return;
        try{
            WindowMetrics metrics=windows.getCurrentWindowMetrics();
            Rect b=metrics.getBounds();
            Insets in=o.full?Insets.NONE:metrics.getWindowInsets().getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            int w=Math.max(1,b.width()-in.left-in.right),h=Math.max(1,b.height()-in.top-in.bottom);
            dial=new Dial(this,o,w,h);
            spanX=w-dial.getMinimumWidth();spanY=h-dial.getMinimumHeight();
            lp=new WindowManager.LayoutParams(dial.getMinimumWidth(),dial.getMinimumHeight(),
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | (o.lock||o.opacity()==0?WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE:0),
                    PixelFormat.TRANSLUCENT);
            lp.gravity=Gravity.TOP|Gravity.LEFT;
            lp.setFitInsetsTypes(o.full?0:WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            if(o.full){
                lp.flags|=WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
                lp.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            }
            lp.setFitInsetsIgnoringVisibility(true);
            lp.alpha=o.lock?Math.min(o.opacity(),getSystemService(InputManager.class).getMaximumObscuringOpacityForTouch()):o.opacity();
            lp.x=pixel(o.p.getFloat("x",.012f),spanX);lp.y=pixel(o.p.getFloat("y",.025f),spanY);
            dial.show(NA,-1,-1,-1,-1,-1,stats.max);
            if(o.full&&!o.yes("physicalPosition",false)){
                Insets old=metrics.getWindowInsets().getInsetsIgnoringVisibility(
                        WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                lp.x=Math.min(spanX,old.left+pixel(o.p.getFloat("x",.012f),spanX-old.left-old.right));
                lp.y=Math.min(spanY,old.top+pixel(o.p.getFloat("y",.025f),spanY-old.top-old.bottom));
                o.p.edit().putBoolean("physicalPosition",true).putFloat("x",fraction(lp.x,spanX))
                        .putFloat("y",fraction(lp.y,spanY)).apply();
            }
            if(!o.lock && lp.alpha>0){
                gesture=new Gesture();dial.setOnTouchListener(gesture);
            }
            windows.addView(dial,lp);
        }catch(RuntimeException e){dial=null;fail("Ошибка окна • "+e.getClass().getSimpleName());return;}
        worker.post(new Poll(o,generation));
    }
    void move(int x,int y){
        if(dial==null)return;
        lp.x=Math.max(0,Math.min(x,spanX));lp.y=Math.max(0,Math.min(y,spanY));
        try{windows.updateViewLayout(dial,lp);}catch(RuntimeException e){fail("Окно недоступно");}
    }
    void save(){
        if(dial!=null)o.p.edit().putFloat("x",fraction(lp.x,spanX)).putFloat("y",fraction(lp.y,spanY)).apply();
    }
    static String line(String path)throws IOException{
        try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(path),StandardCharsets.US_ASCII),256)){
            return r.readLine();
        }
    }
    final class Poll implements Runnable {
        final Options cfg;
        final int version;
        final Cpu cpu=new Cpu();
        int zone;
        Poll(Options c,int v){cfg=c;version=v;zone=ZONES[c.sensor];}
        int resolveZone() throws IOException {
            String name=TYPES[cfg.sensor];
            try{
                if(name.equals(line("/sys/class/thermal/thermal_zone"+zone+"/type")))return zone;
            }catch(FileNotFoundException e){/* Номер мог измениться. */}
            File[] files=new File("/sys/class/thermal").listFiles();
            if(files==null)throw new IOException();
            int found=-1;
            for(File f:files){
                if(!f.getName().matches("thermal_zone[0-9]+"))continue;
                try{
                    if(name.equals(line(f+"/type"))){
                        if(found>=0)return -1;
                        found=Integer.parseInt(f.getName().substring(12));
                    }
                }catch(IOException|SecurityException ignored){}
            }
            return found;
        }
        public void run(){
            Reading r=new Reading();
            if(!cfg.temp&&!cfg.peak&&!log.active(SystemClock.elapsedRealtime()))r.reason="Выключен";
            else try{
                if(zone>=0)zone=resolveZone();
                r.zone=zone;
                String base="/sys/class/thermal/thermal_zone"+zone+"/";
                String type=TYPES[cfg.sensor];
                if(zone<0)r.reason="Зона не найдена или неоднозначна";
                else {
                    r.m=temperature(type,cfg.sensor,line(base+"temp"));
                    if(r.m==NA)r.reason="Некорректное значение";
                }
            }catch(IOException|SecurityException e){
                String msg=String.valueOf(e.getMessage());
                r.reason=e instanceof SecurityException||msg.contains("EACCES")||msg.contains("EPERM")
                        ?"Доступ запрещён":msg.contains("ENOENT")?"Файл отсутствует":"Чтение недоступно • "+e.getClass().getSimpleName();
            }
            r.at=SystemClock.elapsedRealtime();
            if((cfg.mask&1)!=0){
                try{
                    boolean first=cpu.total<0;
                    r.cpu=cpu.read(line("/proc/stat"));
                    if(r.cpu<0)r.cpuReason=first&&cpu.total>=0?"Нужна вторая точка":"Нет корректной разности";
                }catch(IOException|SecurityException e){cpu.total=-1;r.cpuReason="Нет доступа к /proc/stat";}
            }
            if((cfg.mask&2)!=0)try{
                ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();
                getSystemService(ActivityManager.class).getMemoryInfo(mi);
                r.ram=used(mi.totalMem,mi.availMem);
                if(r.ram>=0)r.free=(int)(mi.availMem/1048576);
                else r.ramReason="Ошибка объёма";
            }catch(RuntimeException e){r.ramReason="Ошибка MemoryInfo";}
            if((cfg.mask&4)!=0)try{
                r.status=getSystemService(PowerManager.class).getCurrentThermalStatus();
                if(r.status<0 || r.status>6){r.status=-1;r.statusReason="Неизвестный код";}
            }catch(RuntimeException e){r.statusReason="Ошибка Thermal API";}
            ui.post(()->{
                if(version!=generation || !polling(running,awake,ready))return;
                accept(r);
                worker.postDelayed(this,cfg.period);
            });
        }
    }
    final Runnable expire=()->{
        stats.current=NA;reason="Данные устарели";
        if(dial!=null)dial.show(NA,-1,-1,-1,-1,-1,stats.max);
    };
    void accept(Reading r){
        if(SystemClock.elapsedRealtime()-r.at>=2L*o.period){expire.run();return;}
        last=r;reason=r.reason;cpuReason=r.cpuReason;ramReason=r.ramReason;statusReason=r.statusReason;
        stats.add(r.m,r.status,r.at);
        long wall=System.currentTimeMillis();
        if(r.m!=NA)lastWall=wall;
        dial.show(r.m,heat.update(r.m,o.limits,r.at),r.cpu,r.ram,r.free,r.status,stats.max);
        ui.removeCallbacks(expire);
        ui.postDelayed(expire,Math.max(1,2L*o.period-(SystemClock.elapsedRealtime()-r.at)));
        if(log.active(r.at)){
            String row=wall+";"+r.zone+";"+(r.m==NA?"":r.m)+";"+cell(o.cpu,r.cpu)+";"+
                    cell(o.ram,r.ram)+";"+cell(o.free,r.free)+";"+cell(o.status,r.status);
            worker.post(()->{
                try{log.write(SystemClock.elapsedRealtime(),row);}
                catch(IOException e){log.enable(0,0);ui.post(()->message="Ошибка записи CSV");}
            });
        }
    }
    static String cell(boolean show,int n){return show&&n>=0?String.valueOf(n):"";}
    @Override public void onDestroy(){
        if(running){
            running=false;live=null;log.enable(0,0);pause();
            unregisterReceiver(screen);
            getSystemService(AppOpsManager.class).stopWatchingMode(ops);
            if(thread!=null)thread.quit();
        }
        ui.removeCallbacksAndMessages(null);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
    }
}
