package org.example.carlinkit.monitor;

import android.content.*;

final class Options {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("monitor",0);}
    final SharedPreferences p;
    final int sensor,style,period,mask,mode,touch,align,hold,snap;
    final boolean full,temp;
    static final int[] HOLDS={500,750,1000,1500,2000};
    final boolean icon,unit,vertical,light,lock,ram,free,peak,cpu,status;
    final int[] limits=new int[3],colors=new int[4];
    int get(String k,int d){return p.getInt(k,d);}
    boolean yes(String k,boolean d){return p.getBoolean(k,d);}
    Options(Context c){
        p=prefs(c);
        sensor=get("sensor",0);style=get("style",1);
        period=Core.PERIOD[get("period",2)]*1000;
        mode=get("mode",0);
        icon=yes("icon",true);unit=yes("unit",true);vertical=yes("vertical",false);
        int theme=get("theme",0);
        light=theme==1 || (theme==2 && (c.getResources().getConfiguration().uiMode&48)==16);
        touch=get("touch",yes("lock",true)?2:0);
        lock=touch==2;
        full=yes("full",true);temp=yes("temp",true);
        align=get("align",1);hold=HOLDS[get("hold",2)];
        snap=yes("magnet",true)?get("snap",8):0;
        cpu=yes("cpu",false);ram=yes("ram",false);free=yes("free",false);
        status=yes("status",false);peak=yes("peak",false);
        mask=Core.mask(cpu,ram,free,status);
        for(int i=0;i<3;i++)limits[i]=get("t"+sensor+i,(sensor==0?55:70)+10*i);
        int[] defaults={0xff37dbac,0xffffd45b,0xffff913c,0xffff525c};
        for(int i=0;i<4;i++)colors[i]=get("c"+i,defaults[i]);
    }
    int text(){return get(light?"day":"night",light?0xff152334:0xfff4f9ff);}
    float opacity(){return get("alpha",90)/100f;}
    int background(){return style==0?0:get("bg",76);}
}
